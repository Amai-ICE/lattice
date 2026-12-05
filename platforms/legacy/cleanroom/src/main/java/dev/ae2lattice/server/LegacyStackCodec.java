package dev.ae2lattice.server;

import java.io.IOException;

import appeng.api.storage.data.IAEItemStack;
import appeng.util.item.AEItemStack;
import io.netty.buffer.ByteBuf;
import io.netty.handler.codec.EncoderException;

final class LegacyStackCodec {
    static void write(ByteBuf buffer, IAEItemStack stack) {
        try {
            stack.writeToPacket(buffer);
        } catch (IOException error) {
            throw new EncoderException("Cannot write legacy AE2 stack", error);
        }
    }

    static IAEItemStack read(ByteBuf buffer) {
        return AEItemStack.fromPacket(buffer);
    }

    private LegacyStackCodec() {}
}
