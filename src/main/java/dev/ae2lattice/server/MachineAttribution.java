package dev.ae2lattice.server;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import appeng.api.crafting.IPatternDetails;
import appeng.api.stacks.AEKey;
import dev.ae2lattice.net.SnapshotData.Target;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;

final class MachineAttribution {
    private record Endpoint(MachineResolver.Location location, Direction face) {}
    private record Candidate(PatternTrack step, PatternTrack.InFlight run) {}
    private record Comparison(MachineResolver.Location location, IPatternDetails pattern, Map<AEKey, Long> inputs) {}

    private final MinecraftServer server;
    private final Map<Endpoint, List<MachineResolver.Target>> endpoints = new HashMap<>();
    private final Map<MachineResolver.Location, MachineProbe.Reading> readings = new HashMap<>();
    private final Map<MachineResolver.Location, List<Candidate>> candidates = new HashMap<>();
    private final Map<MachineResolver.Target, Boolean> validation = new java.util.IdentityHashMap<>();
    private boolean indexed;
    private final Map<Comparison, GregTechRecipe.Match> comparisons = new HashMap<>();

    MachineAttribution(MinecraftServer server) {
        this.server = server;
    }

    private void indexCandidates() {
        if (indexed || server == null) return;
        indexed = true;
        LatticeTracker.forEachActive((cpu, track) -> {
            if (cpu.getLevel() == null || cpu.getLevel().getServer() != server) return;
            var waiting = new HashMap<AEKey, Long>();
            for (var step : track.patterns.values()) {
                for (var run : step.inflight) {
                    if (run.remaining.entrySet().stream().noneMatch(entry -> entry.getValue() > 0
                            && waiting.computeIfAbsent(entry.getKey(), cpu.craftingLogic::getWaitingFor) > 0)) continue;
                    var indexed = new java.util.HashSet<MachineResolver.Location>();
                    for (var target : run.targets) {
                        var location = target.machine();
                        if (location == null || !indexed.add(location)) continue;
                        candidates.computeIfAbsent(location, ignored -> new ArrayList<>()).add(new Candidate(step, run));
                    }
                }
            }
        });
    }

    void addHistoricalMachines(PatternTrack step) {
        var added = new java.util.HashSet<Map.Entry<Endpoint, MachineResolver.Location>>();
        for (var run : step.inflight) {
            for (var target : run.targets) {
                if (target.machine() == null) continue;
                var endpoint = new Endpoint(target.endpoint(), target.face());
                var pair = Map.entry(endpoint, target.machine());
                if (!added.contains(pair) && valid(target)) {
                    added.add(pair);
                    step.addMachine(target, null);
                }
            }
        }
    }

    MachineProbe.Reading reading(MachineResolver.Location location) {
        return readings.computeIfAbsent(location, key -> MachineProbe.probe(server, key.dim(), key.pos()));
    }

    Target target(PatternTrack step, MachineResolver.Location location) {
        var current = reading(location);
        if (!current.state().canAccountForExecution()) return Target.UNATTRIBUTED;

        indexCandidates();
        boolean compatible = false;
        boolean unknown = false;
        boolean competingStep = false;
        boolean competingDestination = false;
        for (var candidate : candidates.getOrDefault(location, List.of())) {
            boolean valid = candidate.run.targets.stream()
                    .anyMatch(target -> location.equals(target.machine()) && valid(target));
            if (!valid) continue;
            var match = compare(location, candidate);
            if (match == GregTechRecipe.Match.MISMATCH) continue;
            if (candidate.step != step) {
                competingStep = true;
                continue;
            }
            if (match == GregTechRecipe.Match.UNKNOWN) {
                unknown = true;
                continue;
            }
            compatible = true;
            for (var alternative : candidate.run.targets) {
                var other = alternative.machine();
                if (location.equals(other)) continue;
                if (other == null || !valid(alternative) || (reading(other).state().canAccountForExecution()
                        && compare(other, candidate) != GregTechRecipe.Match.MISMATCH)) {
                    competingDestination = true;
                    break;
                }
            }
        }
        if (compatible) return competingStep || competingDestination ? Target.AMBIGUOUS : Target.LIKELY;
        if (unknown) return competingStep ? Target.AMBIGUOUS : Target.UNATTRIBUTED;
        var recipe = current.gregTechRecipe();
        if (recipe != null && compare(location, new Comparison(location, step.details, Map.of()))
                == GregTechRecipe.Match.MISMATCH) return Target.MISMATCH;
        return Target.UNATTRIBUTED;
    }

    boolean recipeCompatible(PatternTrack step, MachineResolver.Location location) {
        var reading = reading(location);
        if (!reading.state().canAccountForExecution() || reading.gregTechRecipe() == null) return false;

        indexCandidates();
        boolean observedInputs = false;
        for (var candidate : candidates.getOrDefault(location, List.of())) {
            if (candidate.step != step || candidate.run.inputs.isEmpty()
                    || candidate.run.targets.stream().noneMatch(target ->
                            location.equals(target.machine()) && valid(target))) continue;
            observedInputs = true;
            if (compare(location, candidate) == GregTechRecipe.Match.COMPATIBLE) return true;
        }
        return !observedInputs && compare(location, new Comparison(location, step.details, Map.of()))
                == GregTechRecipe.Match.COMPATIBLE;
    }

    private GregTechRecipe.Match compare(MachineResolver.Location location, Candidate candidate) {
        return compare(location, new Comparison(location, candidate.step.details, candidate.run.inputs));
    }

    private GregTechRecipe.Match compare(MachineResolver.Location location, Comparison key) {
        return comparisons.computeIfAbsent(key, ignored -> {
            var recipe = reading(location).gregTechRecipe();
            if (recipe == null) return GregTechRecipe.Match.UNKNOWN;
            try {
                return recipe.compare(key.pattern, key.inputs);
            } catch (RuntimeException | LinkageError ignoredError) {
                // Unfamiliar custom ingredient implementations are inconclusive.
                return GregTechRecipe.Match.UNKNOWN;
            }
        });
    }

    private boolean valid(MachineResolver.Target target) {
        if (server == null) return false;
        var key = new Endpoint(target.endpoint(), target.face());
        return validation.computeIfAbsent(target, ignored ->
                endpoints.computeIfAbsent(key, this::resolveEndpoint).stream().anyMatch(target::sameAssociation));
    }

    private List<MachineResolver.Target> resolveEndpoint(Endpoint endpoint) {
        var level = server.getLevel(endpoint.location.dim());
        return level == null ? List.of()
                : MachineResolver.resolveEndpoint(level, endpoint.location.pos(), endpoint.face, null);
    }
}
