package dev.ae2lattice.server;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

import appeng.api.storage.data.IAEItemStack;
import net.minecraft.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** Detached state of one legacy CPU job, owned by the snapshot rather than AE2. */
public final class LegacyJobSnapshot {
    public final long jobId;
    public final long elapsedNanos;
    public final List<Step> steps;
    private final IAEItemStack finalOutput;

    LegacyJobSnapshot(long jobId, long elapsedNanos, @Nullable IAEItemStack finalOutput,
            List<Step> steps) {
        this.jobId = jobId;
        this.elapsedNanos = elapsedNanos;
        this.finalOutput = finalOutput == null ? null : finalOutput.copy();
        this.steps = Collections.unmodifiableList(new ArrayList<>(steps));
    }

    @Nullable
    public IAEItemStack finalOutput() {
        return finalOutput == null ? null : finalOutput.copy();
    }

    public LegacyJobSnapshot withMachineReadings(Function<LegacyDeliveryEndpoint, LegacyMachineReading> probe) {
        Map<LegacyDeliveryEndpoint, LegacyMachineReading> readings = new HashMap<>();
        List<Step> sampled = new ArrayList<>(steps.size());
        for (Step step : steps) {
            List<Delivery> deliveries = new ArrayList<>(step.deliveries.size());
            for (Delivery delivery : step.deliveries) {
                LegacyDeliveryEndpoint endpoint = delivery.endpoint;
                if (!readings.containsKey(endpoint)) readings.put(endpoint, probe.apply(endpoint));
                deliveries.add(new Delivery(endpoint, readings.get(endpoint)));
            }
            sampled.add(new Step(step.pattern, step.remainingRuns, step.inputs, step.outputs, deliveries));
        }
        return new LegacyJobSnapshot(jobId, elapsedNanos, finalOutput, sampled);
    }

    public static final class Step {
        public final long remainingRuns;
        public final List<Output> outputs;
        public final List<Delivery> deliveries;
        private final ItemStack pattern;
        private final List<IAEItemStack> inputs;

        Step(ItemStack pattern, long remainingRuns, List<IAEItemStack> inputs, List<Output> outputs,
                List<Delivery> deliveries) {
            this.pattern = pattern.copy();
            this.inputs = copyStacks(inputs);
            this.remainingRuns = remainingRuns;
            this.deliveries = Collections.unmodifiableList(new ArrayList<>(deliveries));
            this.outputs = Collections.unmodifiableList(new ArrayList<>(outputs));
        }

        public List<IAEItemStack> inputs() {
            return copyStacks(inputs);
        }

        private static List<IAEItemStack> copyStacks(List<IAEItemStack> stacks) {
            List<IAEItemStack> copy = new ArrayList<>(stacks.size());
            for (IAEItemStack stack : stacks) {
                if (stack != null && stack.getStackSize() > 0) copy.add(stack.copy());
            }
            return Collections.unmodifiableList(copy);
        }

        public ItemStack pattern() {
            return pattern.copy();
        }
    }

    public static final class Delivery {
        public final LegacyDeliveryEndpoint endpoint;
        @Nullable public final LegacyMachineReading reading;

        Delivery(LegacyDeliveryEndpoint endpoint, @Nullable LegacyMachineReading reading) {
            this.endpoint = endpoint;
            this.reading = reading;
        }
    }

    public static final class Output {
        public final long outstanding;
        public final long received;
        private final IAEItemStack key;

        Output(IAEItemStack key, long outstanding, long received) {
            this.key = key.copy();
            this.outstanding = outstanding;
            this.received = received;
        }

        public IAEItemStack key() {
            return key.copy();
        }
    }
}
