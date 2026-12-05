package dev.ae2lattice.legacy;

import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

import appeng.me.cluster.implementations.CraftingCPUCluster;
import dev.ae2lattice.server.LegacyCleanroomMachineProbe;
import dev.ae2lattice.server.LegacyCpuAccess;
import dev.ae2lattice.server.LegacyJobSnapshot;
import dev.ae2lattice.server.LegacyMenuAccess;
import dev.ae2lattice.server.LegacySnapshotBatch;
import dev.ae2lattice.server.LegacySnapshotCodec;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.NetworkManager;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.DimensionManager;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.handshake.NetworkDispatcher;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.relauncher.Side;

final class CleanroomSnapshotChannel {
    private static final SimpleNetworkWrapper CHANNEL = NetworkRegistry.INSTANCE.newSimpleChannel("lattice_legacy" + LegacySnapshotCodec.PROTOCOL);
    private static final Set<UUID> SUBSCRIPTIONS = new HashSet<>();
    private static int ticks;
    private static Consumer<LegacyJobSnapshot> receiver = ignored -> {};

    static void setReceiver(Consumer<LegacyJobSnapshot> snapshotReceiver) {
        receiver = snapshotReceiver;
    }

    static void register() {
        CHANNEL.registerMessage((packet, context) -> {
            EntityPlayerMP sender = context.getServerHandler().player;
            sender.getServerWorld().addScheduledTask(() -> {
                if (packet.open && sender.openContainer instanceof LegacyMenuAccess
                        && present(sender.connection.netManager)) {
                    SUBSCRIPTIONS.add(sender.getUniqueID());
                } else {
                    SUBSCRIPTIONS.remove(sender.getUniqueID());
                }
            });
            return null;
        }, Subscription.class, 0, Side.SERVER);
        CHANNEL.registerMessage((packet, context) -> {
            if (context.side == Side.CLIENT) {
                FMLCommonHandler.instance().getWorldThread(context.netHandler)
                        .addScheduledTask(() -> receiver.accept(packet.job));
            }
            return null;
        }, Snapshot.class, 1, Side.CLIENT);
        MinecraftForge.EVENT_BUS.register(CleanroomSnapshotChannel.class);
    }

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || SUBSCRIPTIONS.isEmpty() || ++ticks % 4 != 0) return;
        MinecraftServer server = FMLCommonHandler.instance().getMinecraftServerInstance();
        if (server == null) return;

        LegacySnapshotBatch snapshots = new LegacySnapshotBatch(endpoint -> {
            WorldServer world = DimensionManager.getWorld(Integer.parseInt(endpoint.dimension));
            return world == null ? null : LegacyCleanroomMachineProbe.read(world, endpoint);
        });
        Iterator<UUID> subscriptions = SUBSCRIPTIONS.iterator();
        while (subscriptions.hasNext()) {
            EntityPlayerMP player = server.getPlayerList().getPlayerByUUID(subscriptions.next());
            if (player == null || !(player.openContainer instanceof LegacyMenuAccess)
                    || !present(player.connection.netManager)) {
                subscriptions.remove();
                continue;
            }
            CraftingCPUCluster cpu = ((LegacyMenuAccess) player.openContainer).ae2lattice$selectedCpu();
            Snapshot packet = new Snapshot();
            packet.job = snapshots.read((LegacyCpuAccess) (Object) cpu);
            CHANNEL.sendTo(packet, player);
        }
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        SUBSCRIPTIONS.remove(event.player.getUniqueID());
    }

    static void clear() {
        SUBSCRIPTIONS.clear();
    }

    static boolean present(NetworkManager connection) {
        if (connection.isLocalChannel()) return true;
        NetworkDispatcher dispatcher = NetworkDispatcher.get(connection);
        return dispatcher != null && LegacySnapshotCodec.PROTOCOL.equals(dispatcher.getModList().get("ae2latticelegacyprobe"));
    }

    static void subscribe(boolean open) {
        Subscription packet = new Subscription();
        packet.open = open;
        CHANNEL.sendToServer(packet);
    }

    public static final class Subscription implements IMessage {
        private boolean open;
        @Override public void fromBytes(ByteBuf buffer) { open = buffer.readBoolean(); }
        @Override public void toBytes(ByteBuf buffer) { buffer.writeBoolean(open); }
    }

    public static final class Snapshot implements IMessage {
        private LegacyJobSnapshot job;
        @Override public void fromBytes(ByteBuf buffer) { job = LegacySnapshotCodec.read(buffer); }
        @Override public void toBytes(ByteBuf buffer) { LegacySnapshotCodec.write(buffer, job); }
    }

    private CleanroomSnapshotChannel() {}
}
