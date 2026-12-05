package dev.ae2lattice.server;

import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.Function;

import org.jetbrains.annotations.Nullable;

/** Shares readings among subscribers for one server tick. */
public final class LegacySnapshotBatch {
    private final Map<LegacyCpuAccess, LegacyJobSnapshot> jobs = new IdentityHashMap<>();
    private final Map<LegacyDeliveryEndpoint, LegacyMachineReading> readings = new HashMap<>();
    private final Function<LegacyDeliveryEndpoint, LegacyMachineReading> probe;

    public LegacySnapshotBatch(Function<LegacyDeliveryEndpoint, LegacyMachineReading> probe) {
        this.probe = probe;
    }

    @Nullable
    public LegacyJobSnapshot read(@Nullable LegacyCpuAccess cpu) {
        if (cpu == null) return null;
        if (!jobs.containsKey(cpu)) {
            LegacyJobSnapshot job = cpu.ae2lattice$snapshot();
            jobs.put(cpu, job == null ? null : job.withMachineReadings(this::readEndpoint));
        }
        return jobs.get(cpu);
    }

    @Nullable
    private LegacyMachineReading readEndpoint(LegacyDeliveryEndpoint endpoint) {
        if (!readings.containsKey(endpoint)) readings.put(endpoint, probe.apply(endpoint));
        return readings.get(endpoint);
    }
}
