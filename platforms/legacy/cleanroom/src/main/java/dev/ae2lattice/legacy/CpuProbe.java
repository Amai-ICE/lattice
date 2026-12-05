package dev.ae2lattice.legacy;

import appeng.api.util.WorldCoord;
import appeng.crafting.CraftingLink;
import appeng.me.cluster.implementations.CraftingCPUCluster;
import appeng.tile.crafting.TileCraftingTile;
import appeng.util.item.AEItemStack;
import dev.ae2lattice.server.LegacyGregTechFixture;
import dev.ae2lattice.server.LegacySnapshotCodec;
import net.minecraft.init.Items;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.fml.common.event.FMLServerStartedEvent;
import appeng.container.implementations.ContainerCraftingCPU;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLServerStoppedEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;

@Mod(modid = "ae2latticelegacyprobe", name = "Lattice legacy CPU development probe", version = LegacySnapshotCodec.PROTOCOL,
        dependencies = "required-after:appliedenergistics2")
public final class CpuProbe {
    @Mod.EventHandler
    public void checkReturns(FMLServerStartedEvent event) {
        if (Boolean.getBoolean("ae2lattice.testLegacyGregTech")) {
            LegacyGregTechFixture.verify(FMLCommonHandler.instance().getMinecraftServerInstance().getWorld(0));
        }

        TileCraftingTile core = new TileCraftingTile() {
            @Override public void saveChanges() {}
        };
        WorldCoord origin = new WorldCoord(0, 0, 0);
        CpuReturnFixture.run(new CraftingCPUCluster(origin, origin), new CraftingCPUCluster(origin, origin), core,
                AEItemStack.fromItemStack(new ItemStack(Items.IRON_INGOT)),
                AEItemStack.fromItemStack(new ItemStack(Items.FLINT)),
                (cpu, requester, id) -> {
                    NBTTagCompound data = new NBTTagCompound();
                    data.setString("CraftID", id);
                    data.setBoolean("req", false);
                    CraftingLink cpuLink = new CraftingLink(data, cpu);
                    data.setBoolean("req", true);
                    return CpuReturnFixture.attach(cpuLink, new CraftingLink(data, requester), id);
                });
    }

    @Mod.EventHandler
    public void check(FMLPreInitializationEvent event) {
        CleanroomSnapshotChannel.register();
        ProbeAssertions.verifyMixins(ContainerCraftingCPU.class);
    }

    @Mod.EventHandler
    public void stopped(FMLServerStoppedEvent event) {
        CleanroomSnapshotChannel.clear();
    }
}
