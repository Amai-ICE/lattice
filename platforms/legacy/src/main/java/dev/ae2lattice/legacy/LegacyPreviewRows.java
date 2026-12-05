package dev.ae2lattice.legacy;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.Locale;
import java.util.function.Function;

import appeng.api.storage.data.IAEItemStack;
import dev.ae2lattice.server.LegacyDeliveryEndpoint;
import dev.ae2lattice.server.LegacyJobSnapshot;
import dev.ae2lattice.server.LegacyMachineReading;
import org.jetbrains.annotations.Nullable;

final class LegacyPreviewRows {
    interface Labels {
        String format(String key, Object... arguments);
    }

    final List<Row> rows = new ArrayList<>();
    @Nullable LegacyPreviewGraph graph;

    static LegacyPreviewRows from(@Nullable LegacyJobSnapshot job, Labels labels,
            Function<IAEItemStack, String> itemName) {
        LegacyPreviewRows result = new LegacyPreviewRows();
        if (job == null) {
            result.rows.add(new Row(labels.format("gui.ae2lattice.empty.no_job"), 0xFFE0E0E0, 0));
            return result;
        }
        result.graph = LegacyPreviewGraph.from(job, itemName);
        IAEItemStack target = job.finalOutput();
        if (target != null) {
            result.rows.add(new Row(labels.format("gui.ae2lattice.cpu.crafting", target.getStackSize(),
                    itemName.apply(target)), 0xFFFFFFFF, 0));
        }
        for (LegacyJobSnapshot.Step step : job.steps) {
            result.rows.add(new Row(labels.format("gui.ae2lattice.node.pending", step.remainingRuns), 0xFFB8B8B8, 0));
            Set<LegacyDeliveryEndpoint> displayed = new HashSet<>();
            for (LegacyJobSnapshot.Delivery delivery : step.deliveries) {
                LegacyMachineReading machine = delivery.reading;
                LegacyDeliveryEndpoint location = machine == null ? delivery.endpoint : machine.machine;
                if (!displayed.add(location)) continue;
                result.rows.add(new Row(labels.format("gui.ae2lattice.machine.tooltip.position",
                        location.x, location.y, location.z, location.dimension), 0xFFFFD47B, 7, location));
                if (machine != null) {
                    String state = machine.active ? "working" : machine.enabled ? "idle" : "suspended";
                    result.rows.add(new Row(labels.format("gui.ae2lattice.machine.state." + state),
                            0xFFB8B8B8, 7));
                    if (machine.maxProgress > 0) {
                        result.rows.add(new Row(labels.format("gui.ae2lattice.machine.progress",
                                String.format(Locale.ROOT, "%.1f", machine.progress / 20.0),
                                String.format(Locale.ROOT, "%.1f", machine.maxProgress / 20.0)), 0xFFB8B8B8, 7));
                    }
                }
            }
            for (LegacyJobSnapshot.Output output : step.outputs) {
                String text = labels.format("gui.ae2latticelegacyprobe.output", itemName.apply(output.key()),
                        output.received, output.outstanding);
                result.rows.add(new Row(text, 0xFFBDE8C8, 7));
            }
        }
        return result;
    }

    static final class Row {
        final String text;
        final int color;
        final int indent;
        @Nullable final LegacyDeliveryEndpoint highlight;

        Row(String text, int color, int indent) {
            this(text, color, indent, null);
        }

        Row(String text, int color, int indent, @Nullable LegacyDeliveryEndpoint highlight) {
            this.text = text;
            this.color = color;
            this.indent = indent;
            this.highlight = highlight;
        }
    }
}
