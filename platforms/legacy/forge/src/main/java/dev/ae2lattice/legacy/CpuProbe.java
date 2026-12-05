package dev.ae2lattice.legacy;

import appeng.crafting.CraftingLink;
import appeng.me.cluster.implementations.CraftingCPUCluster;
import appeng.tile.crafting.CraftingTileEntity;
import appeng.util.item.AEItemStack;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.tileentity.TileEntityType;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.event.server.FMLServerStartedEvent;
import appeng.container.me.crafting.CraftingCPUContainer;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod("ae2latticelegacyprobe")
public final class CpuProbe {
    public CpuProbe() {
        ForgeSnapshotChannel.register();
        DistExecutor.safeRunWhenOn(Dist.CLIENT, () -> ForgeCraftingPreview::register);
        MinecraftForge.EVENT_BUS.addListener(this::checkReturns);
        FMLJavaModLoadingContext.get().getModEventBus().addListener(this::check);
    }

    private void checkReturns(FMLServerStartedEvent event) {
        CraftingTileEntity core = new CraftingTileEntity(TileEntityType.FURNACE) {
            @Override public void saveChanges() {}
        };
        CpuReturnFixture.run(new CraftingCPUCluster(BlockPos.ZERO, BlockPos.ZERO),
                new CraftingCPUCluster(BlockPos.ZERO, BlockPos.ZERO), core,
                AEItemStack.fromItemStack(new ItemStack(Items.IRON_INGOT)),
                AEItemStack.fromItemStack(new ItemStack(Items.FLINT)),
                (cpu, requester, id) -> {
                    CompoundNBT data = new CompoundNBT();
                    data.putString("CraftID", id);
                    data.putBoolean("req", false);
                    CraftingLink cpuLink = new CraftingLink(data, cpu);
                    data.putBoolean("req", true);
                    return CpuReturnFixture.attach(cpuLink, new CraftingLink(data, requester), id);
                });
    }

    private void check(FMLCommonSetupEvent event) {
        ProbeAssertions.verifyMixins(CraftingCPUContainer.class);
    }
}
