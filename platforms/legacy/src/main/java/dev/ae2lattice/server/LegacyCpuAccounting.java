package dev.ae2lattice.server;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.api.storage.data.IAEItemStack;

/** Bridges legacy AE2 stack remainders into a per-CPU output ledger. */
public final class LegacyCpuAccounting {
    private static final int MAX_DESTINATIONS_PER_STEP = 16;
    private static final AtomicLong NEXT_JOB_ID = new AtomicLong();

    private final long jobId = NEXT_JOB_ID.incrementAndGet();
    private final Map<ICraftingPatternDetails, Set<IAEItemStack>> observedOutputs = new LinkedHashMap<>();
    private final Map<ICraftingPatternDetails, LinkedHashSet<LegacyDeliveryEndpoint>> destinations = new LinkedHashMap<>();
    private final OutputLedger<IAEItemStack, ICraftingPatternDetails> ledger = new OutputLedger<>();

    public void restoreOutstanding(IAEItemStack stack) {
        ledger.restoreOutstanding(key(stack), stack.getStackSize());
    }

    public void expect(ICraftingPatternDetails pattern, IAEItemStack stack) {
        IAEItemStack outputKey = key(stack);
        observedOutputs.computeIfAbsent(pattern, ignored -> new LinkedHashSet<>()).add(outputKey);
        ledger.expect(pattern, outputKey, stack.getStackSize());
    }

    public Return beginReturn(IAEItemStack stack) {
        return new Return(key(stack));
    }

    public long received(IAEItemStack stack) {
        return ledger.received(key(stack));
    }

    public void recordDelivery(ICraftingPatternDetails pattern, LegacyDeliveryEndpoint endpoint) {
        LinkedHashSet<LegacyDeliveryEndpoint> history = destinations.computeIfAbsent(pattern, ignored -> new LinkedHashSet<>());
        history.remove(endpoint);
        history.add(endpoint);
        if (history.size() > MAX_DESTINATIONS_PER_STEP) {
            history.remove(history.iterator().next());
        }
    }

    public LegacyJobSnapshot snapshot(Map<ICraftingPatternDetails, Long> remainingRuns,
            long elapsedNanos, IAEItemStack finalOutput) {
        Set<ICraftingPatternDetails> patterns = new LinkedHashSet<>(remainingRuns.keySet());
        patterns.addAll(observedOutputs.keySet());
        patterns.addAll(destinations.keySet());
        ArrayList<LegacyJobSnapshot.Step> steps = new ArrayList<>(patterns.size());
        for (ICraftingPatternDetails pattern : patterns) {
            ArrayList<LegacyJobSnapshot.Output> outputs = new ArrayList<>();
            Set<IAEItemStack> keys = new LinkedHashSet<>(LegacyPatternStacks.outputs(pattern));
            keys.addAll(observedOutputs.getOrDefault(pattern, Collections.emptySet()));
            for (IAEItemStack key : keys) {
                if (key == null) continue;
                outputs.add(new LegacyJobSnapshot.Output(key, ledger.outstanding(pattern, key),
                        ledger.received(pattern, key)));
            }
            ArrayList<LegacyJobSnapshot.Delivery> deliveries = new ArrayList<>();
            LinkedHashSet<LegacyDeliveryEndpoint> history = destinations.get(pattern);
            if (history != null) {
                for (LegacyDeliveryEndpoint endpoint : history) deliveries.add(new LegacyJobSnapshot.Delivery(endpoint, null));
                Collections.reverse(deliveries);
            }
            steps.add(new LegacyJobSnapshot.Step(pattern.getPattern(), remainingRuns.getOrDefault(pattern, 0L),
                    LegacyPatternStacks.inputs(pattern), outputs, deliveries));
        }
        return new LegacyJobSnapshot(jobId, elapsedNanos, finalOutput, steps);
    }

    private static IAEItemStack key(IAEItemStack stack) {
        return stack.copy().setStackSize(1);
    }

    /** One invocation of the CPU insertion method. Nested calls own distinct instances. */
    public final class Return {
        private final IAEItemStack key;
        private long retired;
        private long accepted;

        private Return(IAEItemStack key) {
            this.key = key;
        }

        public void retire(long amount) {
            retired = amount;
        }

        public void accept(long offered, IAEItemStack remainder) {
            accepted = offered - (remainder == null ? 0 : remainder.getStackSize());
        }

        public void settle() {
            ledger.settle(key, retired, accepted, (step, retiredQuantity, receivedQuantity) -> {});
            retired = 0;
            accepted = 0;
        }
    }
}
