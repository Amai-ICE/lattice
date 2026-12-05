package dev.ae2lattice.legacy;

import appeng.container.me.crafting.CraftingCPUContainer;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod("ae2latticelegacyprobe")
public final class CpuProbe {
    public CpuProbe() {
        FMLJavaModLoadingContext.get().getModEventBus().addListener(this::check);
    }

    private void check(FMLCommonSetupEvent event) {
        ProbeAssertions.verifyMixins(CraftingCPUContainer.class);
    }
}
