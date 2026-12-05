package dev.ae2lattice.legacy;

import java.util.HashSet;
import java.util.Iterator;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

import appeng.me.cluster.implementations.CraftingCPUCluster;
import dev.ae2lattice.server.LegacyCpuAccess;
import dev.ae2lattice.server.LegacyJobSnapshot;
import dev.ae2lattice.server.LegacyForgeMachineProbe;
import dev.ae2lattice.server.LegacyMenuAccess;
import dev.ae2lattice.server.LegacySnapshotBatch;
import dev.ae2lattice.server.LegacySnapshotCodec;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.network.NetworkManager;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.RegistryKey;
import net.minecraft.util.registry.Registry;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.fml.event.server.FMLServerStoppedEvent;
import net.minecraftforge.fml.network.NetworkDirection;
import net.minecraftforge.fml.network.NetworkRegistry;
import net.minecraftforge.fml.network.PacketDistributor;
import net.minecraftforge.fml.network.simple.SimpleChannel;
import net.minecraftforge.fml.server.ServerLifecycleHooks;

final class ForgeSnapshotChannel {
    private static final String PROTOCOL = LegacySnapshotCodec.PROTOCOL;
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation("ae2latticelegacyprobe", "crafting"),
            () -> PROTOCOL, NetworkRegistry.acceptMissingOr(PROTOCOL), NetworkRegistry.acceptMissingOr(PROTOCOL));

    private static final Set<UUID> SUBSCRIPTIONS = new HashSet<>();
    private static final int UPDATE_INTERVAL = 4;
    private static int ticks;
    private static Consumer<LegacyJobSnapshot> receiver = ignored -> {};

    static void setReceiver(Consumer<LegacyJobSnapshot> snapshotReceiver) {
        receiver = snapshotReceiver;
    }

    static void register() {
        CHANNEL.registerMessage(0, Subscription.class, (packet, buffer) -> buffer.writeBoolean(packet.open),
                buffer -> new Subscription(buffer.readBoolean()), (packet, contextSupplier) -> {
                    net.minecraftforge.fml.network.NetworkEvent.Context context = contextSupplier.get();
                    context.enqueueWork(() -> {
                        ServerPlayerEntity sender = context.getSender();
                        if (sender != null && CHANNEL.isRemotePresent(sender.connection.connection)) {
                            if (packet.open && sender.containerMenu instanceof LegacyMenuAccess) {
                                SUBSCRIPTIONS.add(sender.getUUID());
                            } else {
                                SUBSCRIPTIONS.remove(sender.getUUID());
                            }
                        }
                    });
                    context.setPacketHandled(true);
                }, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(1, Snapshot.class, (packet, buffer) -> LegacySnapshotCodec.write(buffer, packet.job),
                buffer -> new Snapshot(LegacySnapshotCodec.read(buffer)), (packet, contextSupplier) -> {
                    net.minecraftforge.fml.network.NetworkEvent.Context context = contextSupplier.get();
                    context.enqueueWork(() -> receiver.accept(packet.job));
                    context.setPacketHandled(true);
                }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));

        MinecraftForge.EVENT_BUS.addListener(ForgeSnapshotChannel::tick);
        MinecraftForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent event) ->
                SUBSCRIPTIONS.remove(event.getPlayer().getUUID()));
        MinecraftForge.EVENT_BUS.addListener((FMLServerStoppedEvent event) -> SUBSCRIPTIONS.clear());
    }

    private static void tick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || SUBSCRIPTIONS.isEmpty() || ++ticks % UPDATE_INTERVAL != 0) return;
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) return;
        LegacySnapshotBatch snapshots = new LegacySnapshotBatch(endpoint -> {
            ServerWorld world = server.getLevel(RegistryKey.create(Registry.DIMENSION_REGISTRY,
                    new ResourceLocation(endpoint.dimension)));
            return world == null ? null : LegacyForgeMachineProbe.read(world, endpoint);
        });
        Iterator<UUID> subscriptions = SUBSCRIPTIONS.iterator();
        while (subscriptions.hasNext()) {
            ServerPlayerEntity player = server.getPlayerList().getPlayer(subscriptions.next());
            if (player == null || !(player.containerMenu instanceof LegacyMenuAccess)
                    || !CHANNEL.isRemotePresent(player.connection.connection)) {
                subscriptions.remove();
                continue;
            }
            CraftingCPUCluster cpu = ((LegacyMenuAccess) player.containerMenu).ae2lattice$selectedCpu();
            LegacyJobSnapshot job = snapshots.read((LegacyCpuAccess) (Object) cpu);
            CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new Snapshot(job));
        }
    }

    static boolean present(NetworkManager connection) {
        return CHANNEL.isRemotePresent(connection);
    }

    static void subscribe(boolean open) {
        CHANNEL.sendToServer(new Subscription(open));
    }

    private static final class Subscription {
        final boolean open;
        Subscription(boolean open) { this.open = open; }
    }

    private static final class Snapshot {
        final LegacyJobSnapshot job;
        Snapshot(LegacyJobSnapshot job) { this.job = job; }
    }

    private ForgeSnapshotChannel() {}
}
