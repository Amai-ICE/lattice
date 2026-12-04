package dev.ae2lattice.server;

import java.lang.ref.WeakReference;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

import appeng.api.crafting.IPatternDetails;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.stacks.AEKey;
import appeng.crafting.execution.ExecutingCraftingJob;
import dev.ae2lattice.Lattice;
import dev.ae2lattice.mixin.ExecutingCraftingJobAccessor;
import dev.ae2lattice.net.SnapshotData.Event;

/** Lattice's record of one running job on one CPU. */
public final class JobTrack {
    final WeakReference<ExecutingCraftingJob> job;
    public final long uid = ThreadLocalRandom.current().nextLong();
    final Map<IPatternDetails, PatternTrack> patterns = new LinkedHashMap<>();
    final OutputLedger<AEKey, PatternTrack> outputs = new OutputLedger<>();
    private int nextId;
    int structureVersion;

    private record SeqEvent(long seq, long tick, Event event) {}

    private final ArrayDeque<SeqEvent> events = new ArrayDeque<>();
    private long lastSeq;

    JobTrack(ExecutingCraftingJob job) {
        this.job = new WeakReference<>(job);
        for (var entry : ((ExecutingCraftingJobAccessor) job).ae2lattice$getWaitingFor().list) {
            outputs.restoreOutstanding(entry.getKey(), entry.getLongValue());
        }
    }

    PatternTrack track(IPatternDetails d) {
        var pt = patterns.get(d);
        if (pt == null) {
            pt = new PatternTrack(nextId++, d, ServerHooks.tick());
            patterns.put(d, pt);
            structureVersion++;
        }
        return pt;
    }

    void onPush(IPatternDetails d, ICraftingProvider provider, Map<AEKey, Long> inputs,
            Map<AEKey, Long> expected) {
        long now = ServerHooks.tick();
        var pt = track(d);
        if (!outputs.hasOutstanding(pt)) pt.lastOutputTick = now;
        expected.forEach((key, amount) -> outputs.expect(pt, key, amount));
        addEvent(new Event(pt.id, true, null, 1), now);
        List<MachineResolver.Target> targets;
        try {
            targets = MachineResolver.resolve(provider);
        } catch (RuntimeException | LinkageError error) {
            targets = List.of();
            Lattice.LOG.debug("Lattice: failed to resolve machine evidence", error);
        }
        pt.pushed(targets, inputs, expected);
    }

    public void onReturn(AEKey what, long retired, long accepted) {
        long now = ServerHooks.tick();
        outputs.settle(what, retired, accepted, (step, released, received) -> {
            if (step != null) {
                step.retire(what, released);
                if (received > 0) step.lastOutputTick = now;
            }
            if (received > 0) addEvent(new Event(step != null ? step.id : -1, false, what, received), now);
        });
    }

    private void addEvent(Event e, long now) {
        var last = events.peekLast();
        if (last != null && last.tick == now && last.event.patternId() == e.patternId()
                && last.event.push() == e.push() && java.util.Objects.equals(last.event.key(), e.key())) {
            events.pollLast();
            e = new Event(e.patternId(), e.push(), e.key(), last.event.amount() + e.amount());
            events.addLast(new SeqEvent(last.seq, now, e));
            return;
        }
        events.addLast(new SeqEvent(++lastSeq, now, e));
        while (events.size() > 1024 || (!events.isEmpty() && now - events.peekFirst().tick > 200)) {
            events.pollFirst();
        }
    }

    long lastSeq() {
        return lastSeq;
    }

    List<Event> eventsSince(long seq) {
        var out = new ArrayList<Event>();
        for (var e : events) if (e.seq > seq) out.add(e.event);
        return out;
    }
}
