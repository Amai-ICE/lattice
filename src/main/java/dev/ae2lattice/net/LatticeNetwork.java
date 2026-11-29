package dev.ae2lattice.net;

import dev.ae2lattice.Lattice;
import dev.ae2lattice.client.ClientState;
import dev.ae2lattice.server.ServerHooks;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadHandler;

public final class LatticeNetwork {
    /** Bump when the payload format changes. */
    private static final String PROTOCOL = "10";

    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar(PROTOCOL).optional();
        registrar.playToServer(SubscribePacket.TYPE, SubscribePacket.CODEC, (packet, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                ServerHooks.setSubscribed(player, packet.subscribe());
            }
        });
        IPayloadHandler<SnapshotPacket> handler = (packet, context) -> {};
        if (FMLEnvironment.dist == Dist.CLIENT) {
            handler = ClientState::handleSnapshot;
        }
        registrar.playToClient(SnapshotPacket.TYPE, SnapshotPacket.CODEC, handler);
    }

    public static void sendTo(ServerPlayer player, SnapshotData data) {
        PacketDistributor.sendToPlayer(player, new SnapshotPacket(data));
    }

    public record SubscribePacket(boolean subscribe) implements CustomPacketPayload {
        public static final Type<SubscribePacket> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(Lattice.MOD_ID, "subscribe"));
        public static final StreamCodec<ByteBuf, SubscribePacket> CODEC =
                ByteBufCodecs.BOOL.map(SubscribePacket::new, SubscribePacket::subscribe);

        @Override
        public Type<SubscribePacket> type() {
            return TYPE;
        }
    }

    public record SnapshotPacket(SnapshotData data) implements CustomPacketPayload {
        public static final Type<SnapshotPacket> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(Lattice.MOD_ID, "snapshot"));
        public static final StreamCodec<RegistryFriendlyByteBuf, SnapshotPacket> CODEC =
                StreamCodec.of((buf, packet) -> packet.data().write(buf),
                        buf -> new SnapshotPacket(SnapshotData.read(buf)));

        @Override
        public Type<SnapshotPacket> type() {
            return TYPE;
        }
    }

    private LatticeNetwork() {}
}
