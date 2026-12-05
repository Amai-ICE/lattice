package dev.ae2lattice.legacy;

import appeng.me.cluster.implementations.CraftingCPUCluster;
import dev.ae2lattice.server.LegacyTaskProgress;
import dev.ae2lattice.server.LegacyCpuAccess;
import dev.ae2lattice.server.LegacyMenuAccess;

public final class ProbeAssertions {
    public static void verifyMixins(Class<?> craftingMenu) {
        if (!LegacyCpuAccess.class.isAssignableFrom(CraftingCPUCluster.class)
                || !LegacyMenuAccess.class.isAssignableFrom(craftingMenu)) {
            throw new IllegalStateException("Lattice legacy CPU or menu Mixin missing");
        }
        try {
            Class.forName("appeng.helpers.DualityInterface");
            Class<?> progress = Class.forName("appeng.me.cluster.implementations.CraftingCPUCluster$TaskProgress");
            if (!LegacyTaskProgress.class.isAssignableFrom(progress)) {
                throw new IllegalStateException("Lattice legacy task progress Mixin missing");
            }
        } catch (ClassNotFoundException error) {
            throw new IllegalStateException("AE2 task progress class missing", error);
        }
        System.out.println("Lattice legacy CPU, task progress and crafting menu Mixins applied");
    }

    private ProbeAssertions() {}
}
