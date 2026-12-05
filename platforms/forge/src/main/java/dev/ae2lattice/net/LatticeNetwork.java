package dev.ae2lattice.net;

import java.util.Optional;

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
        CHANNEL.registerMessage(0, SubscribePacket.class, (packet, buf) -> buf.writeBoolean(packet.subscribe()),
                buf -> new SubscribePacket(buf.readBoolean()), (packet, context) -> {
                    var packetContext = context.get();
                    packetContext.enqueueWork(() -> {
                        var player = packetContext.getSender();
                        if (player != null && CHANNEL.isRemotePresent(player.connection.connection)) {
                            ServerHooks.setSubscribed(player, packet.subscribe());
                        }
                    });
                    packetContext.setPacketHandled(true);
                }, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(1, SnapshotPacket.class, (packet, buf) -> packet.data().write(buf),
                buf -> new SnapshotPacket(SnapshotData.read(buf)), (packet, context) -> {
                    var packetContext = context.get();
                    packetContext.enqueueWork(() -> ClientState.accept(packet.data()));
                    packetContext.setPacketHandled(true);
                }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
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
