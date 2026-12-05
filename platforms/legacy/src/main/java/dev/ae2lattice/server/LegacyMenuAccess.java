package dev.ae2lattice.server;

import appeng.me.cluster.implementations.CraftingCPUCluster;
import org.jetbrains.annotations.Nullable;

public interface LegacyMenuAccess {
    @Nullable CraftingCPUCluster ae2lattice$selectedCpu();
}
