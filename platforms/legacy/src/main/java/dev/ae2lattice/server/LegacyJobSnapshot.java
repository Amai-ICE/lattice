package dev.ae2lattice.server;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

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

    public static final class Step {
        public final long remainingRuns;
        public final List<Output> outputs;
        private final ItemStack pattern;

        Step(ItemStack pattern, long remainingRuns, List<Output> outputs) {
            this.pattern = pattern.copy();
            this.remainingRuns = remainingRuns;
            this.outputs = Collections.unmodifiableList(new ArrayList<>(outputs));
        }

        public ItemStack pattern() {
            return pattern.copy();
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
