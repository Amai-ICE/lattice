package dev.ae2lattice.net;

import dev.ae2lattice.Lattice;
import dev.ae2lattice.client.ClientState;
import dev.ae2lattice.server.ServerHooks;
import net.minecraft.network.Connection;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public final class LatticeNetwork {
    private static final String PROTOCOL = "forge-1";
    private static final SimpleChannel CHANNEL = NetworkRegistry.ChannelBuilder
            .named(new ResourceLocation(Lattice.MOD_ID, "monitor"))
            .networkProtocolVersion(() -> PROTOCOL)
            .clientAcceptedVersions(LatticeNetwork::accepts)
            .serverAcceptedVersions(LatticeNetwork::accepts)
            .simpleChannel();

    private static boolean accepts(String version) {
        return PROTOCOL.equals(version) || NetworkRegistry.ABSENT.equals(version)
                || NetworkRegistry.ACCEPTVANILLA.equals(version);
    }

    public static void register() {
        CHANNEL.messageBuilder(SubscribePacket.class, 0, NetworkDirection.PLAY_TO_SERVER)
                .encoder((packet, buf) -> buf.writeBoolean(packet.subscribe()))
                .decoder(buf -> new SubscribePacket(buf.readBoolean()))
                .consumerMainThread((packet, context) -> {
                    var player = context.get().getSender();
                    if (player != null && CHANNEL.isRemotePresent(player.connection.connection)) {
                        ServerHooks.setSubscribed(player, packet.subscribe());
                    }
                })
                .add();
        CHANNEL.messageBuilder(SnapshotPacket.class, 1, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((packet, buf) -> packet.data().write(buf))
                .decoder(buf -> new SnapshotPacket(SnapshotData.read(buf)))
                .consumerMainThread((packet, context) -> ClientState.accept(packet.data()))
                .add();
    }

    public static void sendTo(ServerPlayer player, SnapshotData data) {
        if (CHANNEL.isRemotePresent(player.connection.connection)) {
            CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new SnapshotPacket(data));
        }
    }

    public static boolean isRemotePresent(Connection connection) {
        return CHANNEL.isRemotePresent(connection);
    }

    public static void subscribe(boolean subscribe) {
        CHANNEL.sendToServer(new SubscribePacket(subscribe));
    }

    private record SubscribePacket(boolean subscribe) {}
    private record SnapshotPacket(SnapshotData data) {}

    private LatticeNetwork() {}
}
