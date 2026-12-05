package dev.ae2lattice.legacy;

import appeng.container.implementations.ContainerCraftingCPU;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;

@Mod(modid = "ae2latticelegacyprobe", name = "Lattice legacy CPU development probe", version = "1",
        dependencies = "required-after:appliedenergistics2")
public final class CpuProbe {
    @Mod.EventHandler
    public void check(FMLPreInitializationEvent event) {
        ProbeAssertions.verifyMixins(ContainerCraftingCPU.class);
    }
}
