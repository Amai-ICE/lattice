package dev.ae2lattice.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.stream.IntStream;

import dev.ae2lattice.client.TreeModel.Status;
import dev.ae2lattice.net.SnapshotData.MachineInfo;
import dev.ae2lattice.net.SnapshotData.MachineState;
import dev.ae2lattice.net.SnapshotData.PatternState;
import dev.ae2lattice.net.SnapshotData.Target;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

class TreeProcessingStatusTest {
    @ParameterizedTest(name = "{0} CPU(s), {1} machine(s)")
    @CsvSource({"1, 1, LIKELY", "1, 2, AMBIGUOUS", "2, 1, AMBIGUOUS", "2, 2, AMBIGUOUS"})
    void workingMatchesShowProcessing(int cpuCount, int machineCount, Target attribution) {
        var machines = IntStream.range(0, machineCount)
                .mapToObj(index -> machine(index, MachineState.WORKING, attribution, true)).toList();
        for (int cpu = 0; cpu < cpuCount; cpu++) {
            var step = new PatternState(0, 0, 1, 0, machines, null);
            assertEquals(Status.CRAFTING, status(step));
            assertTrue(step.processingCompatibleRecipe());
            for (var machine : step.machines()) {
                assertEquals(attribution, machine.target());
                assertEquals(attribution == Target.LIKELY, machine.workingOnThisStep(step.inMachines()));
            }
        }
    }

    @ParameterizedTest
    @EnumSource(value = MachineState.class, names = {"IDLE", "WAITING", "SUSPENDED"})
    void inactiveMachinesDoNotShowProcessing(MachineState state) {
        var step = step(0, 1, machine(0, state, Target.AMBIGUOUS, state != MachineState.IDLE));
        assertFalse(step.processingCompatibleRecipe());
        assertEquals(Status.AWAITING_OUTPUT, status(step));
    }

    @ParameterizedTest
    @EnumSource(value = Target.class, names = {"MISMATCH", "AMBIGUOUS", "UNATTRIBUTED"})
    void workingWithoutAMatchDoesNotShowProcessing(Target target) {
        var step = step(0, 1, machine(0, MachineState.WORKING, target, false));
        assertFalse(step.processingCompatibleRecipe());
        assertEquals(target == Target.MISMATCH ? Status.QUEUED : Status.AWAITING_OUTPUT, status(step));
    }

    @Test
    void compatibleWorkTakesPrecedenceOverAStalledSibling() {
        var waiting = machine(0, MachineState.WAITING, Target.LIKELY, true);
        var working = machine(1, MachineState.WORKING, Target.AMBIGUOUS, true);
        assertEquals(Status.STALLED, status(step(0, 1, waiting)));
        var step = step(0, 1, waiting, working);
        assertEquals(Status.CRAFTING, status(step));
        assertEquals(waiting, step.problem());
    }

    @Test
    void compatibleWorkAppliesOnlyToAnUnfinishedStep() {
        var working = machine(0, MachineState.WORKING, Target.UNATTRIBUTED, true);
        assertEquals(Status.CRAFTING, status(step(1, 0, working)));
        assertEquals(Status.DONE, status(step(0, 0, working)));
    }

    private static Status status(PatternState step) {
        var model = new TreeModel();
        model.states.put(step.id(), step);
        return model.status(new TreeModel.Node(null, step.id()));
    }

    private static PatternState step(long remainingRuns, long outstandingOutputs, MachineInfo... machines) {
        return new PatternState(0, remainingRuns, outstandingOutputs, 0, List.of(machines), null);
    }

    private static MachineInfo machine(int index, MachineState state, Target target, boolean compatible) {
        return new MachineInfo(new BlockPos(index, 0, 0), ResourceLocation.withDefaultNamespace("overworld"),
                null, null, state, 0, 0, null, target, null,
                List.of(), List.of(), null, compatible);
    }
}
