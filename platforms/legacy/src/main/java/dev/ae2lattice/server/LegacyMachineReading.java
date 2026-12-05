package dev.ae2lattice.server;

/** Current state from a loaded machine. The delivery endpoint remains a separate coordinate. */
public final class LegacyMachineReading {
    public final LegacyDeliveryEndpoint machine;
    public final boolean active;
    public final boolean enabled;
    public final int progress;
    public final int maxProgress;

    public LegacyMachineReading(LegacyDeliveryEndpoint machine, boolean active, boolean enabled,
            int progress, int maxProgress) {
        this.machine = machine;
        this.active = active;
        this.enabled = enabled;
        this.progress = progress;
        this.maxProgress = maxProgress;
    }
}
