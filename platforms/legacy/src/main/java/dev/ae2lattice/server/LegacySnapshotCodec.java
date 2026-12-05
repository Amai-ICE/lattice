package dev.ae2lattice.server;

import java.util.ArrayList;
import java.util.List;

import appeng.api.storage.data.IAEItemStack;
import appeng.util.item.AEItemStack;
import io.netty.buffer.ByteBuf;
import io.netty.handler.codec.DecoderException;
import java.nio.charset.StandardCharsets;
import net.minecraft.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** Target-local wire layout for detached legacy crafting job snapshots. */
public final class LegacySnapshotCodec {
    public static final String PROTOCOL = "5";
    private static final int FORMAT = Integer.parseInt(PROTOCOL);

    public static void write(ByteBuf buffer, @Nullable LegacyJobSnapshot snapshot) {
        buffer.writeByte(FORMAT);
        buffer.writeBoolean(snapshot != null);
        if (snapshot == null) return;
        buffer.writeLong(snapshot.jobId);
        buffer.writeLong(snapshot.elapsedNanos);
        writeStack(buffer, snapshot.finalOutput());
        buffer.writeInt(snapshot.steps.size());
        for (LegacyJobSnapshot.Step step : snapshot.steps) {
            writeStack(buffer, AEItemStack.fromItemStack(step.pattern()));
            buffer.writeLong(step.remainingRuns);
            List<IAEItemStack> inputs = step.inputs();
            buffer.writeInt(inputs.size());
            for (IAEItemStack input : inputs) LegacyStackCodec.write(buffer, input);
            buffer.writeInt(step.deliveries.size());
            for (LegacyJobSnapshot.Delivery delivery : step.deliveries) {
                writeEndpoint(buffer, delivery.endpoint);
                writeMachine(buffer, delivery.reading);
            }
            buffer.writeInt(step.outputs.size());
            for (LegacyJobSnapshot.Output output : step.outputs) {
                LegacyStackCodec.write(buffer, output.key());
                buffer.writeLong(output.outstanding);
                buffer.writeLong(output.received);
            }
        }
    }

    @Nullable
    public static LegacyJobSnapshot read(ByteBuf buffer) {
        if (buffer.readUnsignedByte() != FORMAT) {
            throw new DecoderException("Unsupported Lattice legacy snapshot format");
        }
        if (!buffer.readBoolean()) return null;
        long id = buffer.readLong();
        long elapsed = buffer.readLong();
        IAEItemStack target = readStack(buffer);
        int stepCount = readCount(buffer, 1 + Long.BYTES + 2 * Integer.BYTES);
        List<LegacyJobSnapshot.Step> steps = new ArrayList<>(stepCount);
        for (int step = 0; step < stepCount; step++) {
            IAEItemStack pattern = readStack(buffer);
            long remaining = buffer.readLong();
            int inputCount = readCount(buffer, 1);
            List<IAEItemStack> inputs = new ArrayList<>(inputCount);
            for (int input = 0; input < inputCount; input++) inputs.add(LegacyStackCodec.read(buffer));
            int deliveryCount = readCount(buffer, 2);
            List<LegacyJobSnapshot.Delivery> deliveries = new ArrayList<>(deliveryCount);
            for (int delivery = 0; delivery < deliveryCount; delivery++) {
                LegacyDeliveryEndpoint endpoint = readEndpoint(buffer);
                if (endpoint == null) throw new DecoderException("Missing legacy delivery destination");
                deliveries.add(new LegacyJobSnapshot.Delivery(endpoint, readMachine(buffer)));
            }
            int outputCount = readCount(buffer, 2 * Long.BYTES + 1);
            List<LegacyJobSnapshot.Output> outputs = new ArrayList<>(outputCount);
            for (int output = 0; output < outputCount; output++) {
                IAEItemStack key = LegacyStackCodec.read(buffer);
                if (key == null) throw new DecoderException("Missing legacy AE2 output key");
                outputs.add(new LegacyJobSnapshot.Output(key, buffer.readLong(), buffer.readLong()));
            }
            steps.add(new LegacyJobSnapshot.Step(pattern == null ? ItemStack.EMPTY : pattern.createItemStack(),
                    remaining, inputs, outputs, deliveries));
        }
        return new LegacyJobSnapshot(id, elapsed, target, steps);
    }

    private static void writeMachine(ByteBuf buffer, @Nullable LegacyMachineReading reading) {
        writeEndpoint(buffer, reading == null ? null : reading.machine);
        if (reading != null) {
            buffer.writeBoolean(reading.active);
            buffer.writeBoolean(reading.enabled);
            buffer.writeInt(reading.progress);
            buffer.writeInt(reading.maxProgress);
        }
    }

    @Nullable
    private static LegacyMachineReading readMachine(ByteBuf buffer) {
        LegacyDeliveryEndpoint endpoint = readEndpoint(buffer);
        if (endpoint == null) return null;
        return new LegacyMachineReading(endpoint, buffer.readBoolean(), buffer.readBoolean(),
                buffer.readInt(), buffer.readInt());
    }

    private static void writeEndpoint(ByteBuf buffer, @Nullable LegacyDeliveryEndpoint endpoint) {
        buffer.writeBoolean(endpoint != null);
        if (endpoint == null) return;
        byte[] dimension = endpoint.dimension.getBytes(StandardCharsets.UTF_8);
        buffer.writeInt(dimension.length);
        buffer.writeBytes(dimension);
        buffer.writeInt(endpoint.x);
        buffer.writeInt(endpoint.y);
        buffer.writeInt(endpoint.z);
    }

    @Nullable
    private static LegacyDeliveryEndpoint readEndpoint(ByteBuf buffer) {
        if (!buffer.readBoolean()) return null;
        int length = readCount(buffer, 1);
        byte[] dimension = new byte[length];
        buffer.readBytes(dimension);
        return new LegacyDeliveryEndpoint(new String(dimension, StandardCharsets.UTF_8),
                buffer.readInt(), buffer.readInt(), buffer.readInt());
    }

    private static int readCount(ByteBuf buffer, int minimumEntryBytes) {
        int count = buffer.readInt();
        if (count < 0 || count > buffer.readableBytes() / minimumEntryBytes) {
            throw new DecoderException("Invalid Lattice legacy snapshot entry count");
        }
        return count;
    }

    private static void writeStack(ByteBuf buffer, @Nullable IAEItemStack stack) {
        buffer.writeBoolean(stack != null);
        if (stack != null) LegacyStackCodec.write(buffer, stack);
    }

    @Nullable
    private static IAEItemStack readStack(ByteBuf buffer) {
        return buffer.readBoolean() ? LegacyStackCodec.read(buffer) : null;
    }

    private LegacySnapshotCodec() {}
}
