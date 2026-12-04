package dev.ae2lattice.net;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import dev.ae2lattice.net.SnapshotData.Target;
import org.junit.jupiter.api.Test;

class MachineAttributionTest {
    @Test
    void onlyLegacyUnknownUsesOutstandingOutputAsFallback() {
        assertTrue(Target.UNKNOWN.workingOnThisStep(1));
        assertFalse(Target.UNKNOWN.workingOnThisStep(0));
        assertTrue(Target.LIKELY.workingOnThisStep(1));
        for (var target : List.of(Target.AMBIGUOUS, Target.MISMATCH, Target.UNATTRIBUTED)) {
            assertFalse(target.workingOnThisStep(1));
        }
    }
}
