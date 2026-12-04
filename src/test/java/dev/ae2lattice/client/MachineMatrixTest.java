package dev.ae2lattice.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

class MachineMatrixTest {
    @Test
    void laysOutVariableMatchCounts() {
        assertEquals(1, MachineMatrix.rows(0, true));
        assertEquals(1, MachineMatrix.rows(1, true));
        assertEquals(1, MachineMatrix.rows(2, false));
        assertEquals(2, MachineMatrix.rows(3, false));
        assertEquals(2, MachineMatrix.columns(4));
        assertEquals(2, MachineMatrix.rows(4, false));
        assertEquals(3, MachineMatrix.columns(8));
        assertEquals(3, MachineMatrix.rows(8, false));
    }

    @Test
    void reservesSeparateSpaceForNonMatchingMachinesOnlyWhenThereIsAMatrix() {
        assertEquals(1, MachineMatrix.rows(1, true));
        assertEquals(2, MachineMatrix.rows(2, true));
        assertEquals(3, MachineMatrix.rows(4, true));
    }
    @Test
    void chipHitTestStopsAtTheEdgesOfItsOwnCell() {
        var cell = new MachineMatrix.Cell(55, MachineMatrix.PITCH, 53, List.of(), true);
        assertTrue(cell.contains(55, MachineMatrix.PITCH));
        assertTrue(cell.contains(107.9, MachineMatrix.PITCH + TreeModel.CHIP_H - 0.1));
        assertFalse(cell.contains(108, MachineMatrix.PITCH));
        assertFalse(cell.contains(55, MachineMatrix.PITCH + TreeModel.CHIP_H));
    }
}
