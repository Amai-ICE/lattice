package dev.ae2lattice.server;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

import org.junit.jupiter.api.Test;

class OutputLedgerTest {
    private final OutputLedger<String, Integer> ledger = new OutputLedger<>();
    private final List<Allocation> allocations = new ArrayList<>();

    private static final class Allocation {
        private final Integer step;
        private final long retired;
        private final long received;

        private Allocation(Integer step, long retired, long received) {
            this.step = step;
            this.retired = retired;
            this.received = received;
        }

        @Override
        public boolean equals(Object object) {
            if (!(object instanceof Allocation)) return false;
            Allocation other = (Allocation) object;
            return Objects.equals(step, other.step) && retired == other.retired && received == other.received;
        }

        @Override
        public int hashCode() {
            return Objects.hash(step, retired, received);
        }

        @Override
        public String toString() {
            return "Allocation[" + step + ", retired=" + retired + ", received=" + received + "]";
        }
    }

    @Test
    void splitsOneReceiptBetweenMatchingStepsInPushOrder() {
        ledger.expect(1, "iron", 3);
        ledger.expect(2, "iron", 4);
        ledger.expect(1, "iron", 3);
        ledger.expect(1, "slag", 2);

        settle("iron", 5, 5);
        assertEquals(Arrays.asList(new Allocation(1, 3, 3), new Allocation(2, 2, 2)), allocations);
        assertEquals(3, ledger.outstanding(1, "iron"));
        assertEquals(2, ledger.outstanding(2, "iron"));
        assertEquals(2, ledger.outstanding(1, "slag"));

        settle("slag", 1, 1);
        settle("iron", 5, 4);
        assertEquals(9, ledger.received("iron"));
        assertEquals(5, ledger.received(1, "iron"));
        assertEquals(4, ledger.received(2, "iron"));
        assertEquals(0, ledger.outstanding(1, "iron"));
        assertEquals(0, ledger.outstanding(2, "iron"));
        assertEquals(1, ledger.received(1, "slag"));
        assertEquals(1, ledger.outstanding(1, "slag"));
    }

    @Test
    void retiresRejectedOutputWithoutCreditingIt() {
        ledger.expect(1, "iron", 10);

        settle("iron", 6, 4);
        settle("iron", 4, 0);

        assertEquals(0, ledger.outstanding(1, "iron"));
        assertEquals(4, ledger.received(1, "iron"));
        assertEquals(4, ledger.received("iron"));
    }

    @Test
    void keepsRestoredAndUnmatchedReturnsAtJobLevel() {
        ledger.restoreOutstanding("iron", 3);
        ledger.expect(1, "iron", 2);

        settle("iron", 6, 6);

        assertEquals(Arrays.asList(new Allocation(null, 3, 3), new Allocation(1, 2, 2),
                new Allocation(null, 1, 1)), allocations);
        assertEquals(2, ledger.received(1, "iron"));
        assertEquals(6, ledger.received("iron"));
    }

    private void settle(String key, long retired, long accepted) {
        ledger.settle(key, retired, accepted,
                (step, released, received) -> allocations.add(new Allocation(step, released, received)));
    }
}
