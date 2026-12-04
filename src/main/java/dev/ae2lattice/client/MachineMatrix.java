package dev.ae2lattice.client;

import java.util.ArrayList;
import java.util.List;

import dev.ae2lattice.net.SnapshotData.MachineInfo;
import dev.ae2lattice.net.SnapshotData.PatternState;
import org.jetbrains.annotations.Nullable;

/** Cell geometry shared by drawing, hit testing, and graph layout. */
final class MachineMatrix {
    static final int INSET = 6;
    static final int GAP = 2;
    static final int WIDTH = TreeModel.NODE_W - 2 * INSET;
    static final int PITCH = TreeModel.CHIP_H + GAP;

    record Cell(int x, int y, int width, List<MachineInfo> machines, boolean matrix) {
        boolean contains(double px, double py) {
            return px >= x && px < x + width && py >= y && py < y + TreeModel.CHIP_H;
        }
    }

    static List<Cell> cells(PatternState step) {
        var machines = step.machines();
        if (machines.isEmpty()) return List.of();
        var matches = machines.stream().filter(MachineInfo::recipeCompatible).toList();
        if (matches.size() < 2) return List.of(new Cell(0, 0, WIDTH, machines, false));

        var cells = new ArrayList<Cell>();
        int columns = columns(matches.size());
        int usable = WIDTH - (columns - 1) * GAP;
        for (int i = 0; i < matches.size(); i++) {
            int column = i % columns;
            int left = column * usable / columns;
            int right = (column + 1) * usable / columns;
            cells.add(new Cell(left + column * GAP, (i / columns) * PITCH, right - left,
                    List.of(matches.get(i)), true));
        }
        var others = machines.stream().filter(machine -> !machine.recipeCompatible()).toList();
        if (!others.isEmpty()) {
            cells.add(new Cell(0, rows(matches.size(), false) * PITCH, WIDTH, others, false));
        }
        return cells;
    }

    static int height(@Nullable PatternState step) {
        if (step == null) return TreeModel.CHIP_H;
        int matches = 0;
        for (var machine : step.machines()) if (machine.recipeCompatible()) matches++;
        return rows(matches, matches != step.machines().size()) * PITCH - GAP;
    }

    static int rows(int matches, boolean hasOthers) {
        if (matches < 2) return 1;
        int columns = columns(matches);
        return (matches + columns - 1) / columns + (hasOthers ? 1 : 0);
    }

    static int columns(int matches) {
        return (int) Math.ceil(Math.sqrt(matches));
    }

    private MachineMatrix() {}
}
