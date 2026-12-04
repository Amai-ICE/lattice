package dev.ae2lattice.server;

import java.lang.ref.WeakReference;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

import appeng.api.crafting.IPatternDetails;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * What Lattice has observed about one pattern in one job: which machines it went to, and when output last came
 * back. The actual state (in machines / scheduled / stored) always comes from AE2, and machine state from the
 * machine itself.
 */
public final class PatternTrack {
    public final int id;
    public final IPatternDetails details;
    /** Oldest first. Bounded delivery evidence for machine attribution. */
    final ArrayDeque<InFlight> inflight = new ArrayDeque<>();
    private final Map<AEKey, Long> omittedEvidence = new HashMap<>();
    final Map<String, MachineSlot> machines = new LinkedHashMap<>();
    final Map<MachineResolver.Location, MachineResolver.Target> history = new LinkedHashMap<>();
    /** Last time output came back (or when the current wait started). Measured, not estimated. */
    long lastOutputTick;

    static final class InFlight {
        final Map<AEKey, Long> remaining = new HashMap<>();

        final java.util.List<MachineResolver.Target> targets;
        final Map<AEKey, Long> inputs;

        InFlight(java.util.List<MachineResolver.Target> targets, Map<AEKey, Long> inputs) {
            this.targets = targets;
            this.inputs = inputs;
        }
    }

    static final class MachineSlot {
        final BlockPos pos;
        final ResourceKey<Level> dim;
        final ItemStack icon;
        final Component name;
        WeakReference<ICraftingProvider> provider;
        final java.util.List<MachineResolver.Target> targets = new java.util.ArrayList<>();

        MachineSlot(BlockPos pos, ResourceKey<Level> dim, ItemStack icon, Component name, ICraftingProvider provider) {
            this.pos = pos;
            this.dim = dim;
            this.icon = icon;
            this.name = name;
            this.provider = new WeakReference<>(provider);
        }
    }

    PatternTrack(int id, IPatternDetails details, long now) {
        this.id = id;
        this.details = details;
        this.lastOutputTick = now;
    }

    boolean produces(AEKey key) {
        for (GenericStack o : details.getOutputs()) if (o != null && o.what().equals(key)) return true;
        return false;
    }

    void pushed(java.util.List<MachineResolver.Target> targets, Map<AEKey, Long> inputs,
            Map<AEKey, Long> expected) {
        var f = new InFlight(targets, inputs);
        for (var target : targets) {
            if (target.machine() != null && history.size() < 12) history.putIfAbsent(target.machine(), target);
        }
        f.remaining.putAll(expected);
        if (f.remaining.isEmpty()) return;
        inflight.addLast(f);
        if (inflight.size() > 4096) {
            inflight.removeFirst().remaining.forEach((key, amount) -> omittedEvidence.merge(key, amount, Long::sum));
        }
    }

    void retire(AEKey key, long amount) {
        // Retire older pushes whose machine evidence was dropped before touching newer evidence.
        long omitted = omittedEvidence.getOrDefault(key, 0L);
        long skipped = Math.min(omitted, amount);
        if (skipped == omitted) omittedEvidence.remove(key);
        else omittedEvidence.put(key, omitted - skipped);
        amount -= skipped;

        var runs = inflight.iterator();
        while (runs.hasNext() && amount > 0) {
            var run = runs.next();
            long available = run.remaining.getOrDefault(key, 0L);
            long released = Math.min(amount, available);
            if (released == 0) continue;
            amount -= released;
            if (released == available) run.remaining.remove(key);
            else run.remaining.put(key, available - released);
            if (run.remaining.isEmpty()) runs.remove();
        }
    }

    void addMachine(MachineResolver.Target t, ICraftingProvider provider) {
        if (t.machine() == null) return;
        String k = t.machine().dim().location() + "@" + t.machine().pos().asLong();
        var slot = machines.get(k);
        if (slot == null) {
            slot = new MachineSlot(t.machine().pos(), t.machine().dim(), t.icon(), t.name(), provider);
            machines.put(k, slot);
        } else if (provider != null) {
            slot.provider = new WeakReference<>(provider);
        }
        if (!slot.targets.contains(t)) slot.targets.add(t);
    }
}
