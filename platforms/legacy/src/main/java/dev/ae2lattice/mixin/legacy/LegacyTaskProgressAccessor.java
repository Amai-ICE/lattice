package dev.ae2lattice.mixin.legacy;

import dev.ae2lattice.server.LegacyTaskProgress;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(targets = "appeng.me.cluster.implementations.CraftingCPUCluster$TaskProgress", remap = false)
public interface LegacyTaskProgressAccessor extends LegacyTaskProgress {
    @Override
    @Accessor("value")
    long ae2lattice$remainingRuns();
}
