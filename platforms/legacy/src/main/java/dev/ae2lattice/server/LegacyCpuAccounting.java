package dev.ae2lattice.server;

import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.api.storage.data.IAEItemStack;

/** Bridges legacy AE2 stack remainders into a per-CPU output ledger. */
public final class LegacyCpuAccounting {
    private final OutputLedger<IAEItemStack, ICraftingPatternDetails> ledger = new OutputLedger<>();

    public void restoreOutstanding(IAEItemStack stack) {
        ledger.restoreOutstanding(key(stack), stack.getStackSize());
    }

    public void expect(ICraftingPatternDetails pattern, IAEItemStack stack) {
        ledger.expect(pattern, key(stack), stack.getStackSize());
    }

    public Return beginReturn(IAEItemStack stack) {
        return new Return(key(stack));
    }

    public long received(IAEItemStack stack) {
        return ledger.received(key(stack));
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
