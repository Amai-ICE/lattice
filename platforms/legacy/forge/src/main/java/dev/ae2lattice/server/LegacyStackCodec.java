package dev.ae2lattice.server;

import appeng.api.storage.data.IAEItemStack;
import appeng.util.item.AEItemStack;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.PacketBuffer;

final class LegacyStackCodec {
    static void write(ByteBuf buffer, IAEItemStack stack) {
        stack.writeToPacket(new PacketBuffer(buffer));
    }

    static IAEItemStack read(ByteBuf buffer) {
        return AEItemStack.fromPacket(new PacketBuffer(buffer));
    }

    private LegacyStackCodec() {}
}
