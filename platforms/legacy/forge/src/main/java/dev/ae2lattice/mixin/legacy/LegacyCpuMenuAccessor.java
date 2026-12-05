package dev.ae2lattice.mixin.legacy;

import appeng.container.me.crafting.CraftingCPUContainer;
import appeng.me.cluster.implementations.CraftingCPUCluster;
import dev.ae2lattice.server.LegacyMenuAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = CraftingCPUContainer.class, remap = false)
public interface LegacyCpuMenuAccessor extends LegacyMenuAccess {
    @Override
    @Accessor("cpu")
    CraftingCPUCluster ae2lattice$selectedCpu();
}
