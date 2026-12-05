package dev.ae2lattice.legacy;

import appeng.me.cluster.implementations.CraftingCPUCluster;
import dev.ae2lattice.server.LegacyCpuAccess;
import dev.ae2lattice.server.LegacyMenuAccess;

public final class ProbeAssertions {
    public static void verifyMixins(Class<?> craftingMenu) {
        if (!LegacyCpuAccess.class.isAssignableFrom(CraftingCPUCluster.class)
                || !LegacyMenuAccess.class.isAssignableFrom(craftingMenu)) {
            throw new IllegalStateException("Lattice legacy CPU or menu Mixin missing");
        }
        System.out.println("Lattice legacy CPU and crafting menu Mixins applied");
    }

    private ProbeAssertions() {}
}
