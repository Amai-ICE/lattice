package dev.ae2lattice.legacy;

import appeng.api.util.WorldCoord;
import appeng.crafting.CraftingLink;
import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.container.ContainerNull;
import appeng.helpers.DualityInterface;
import java.util.EnumSet;
import appeng.me.cluster.implementations.CraftingCPUCluster;
import appeng.tile.crafting.TileCraftingTile;
import appeng.util.item.AEItemStack;
import dev.ae2lattice.server.LegacyGregTechFixture;
import dev.ae2lattice.server.LegacySnapshotCodec;
import dev.ae2lattice.server.LegacyDeliveryEndpoint;
import net.minecraft.init.Items;
import net.minecraft.init.Blocks;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.tileentity.TileEntityHopper;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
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
        if (Boolean.getBoolean("ae2lattice.testLegacyDispatch")) {
            verifyDispatch(FMLCommonHandler.instance().getMinecraftServerInstance().getWorld(0));
        }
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

    private static void verifyDispatch(WorldServer world) {
        BlockPos source = world.getSpawnPoint().up(26);
        BlockPos target = source.east();
        if (!(world.isBlockLoaded(source) && world.isBlockLoaded(target) && world.isAirBlock(source) && world.isAirBlock(target))) {
            throw new IllegalStateException("Dispatch fixture requires two empty loaded positions");
        }
        try {
            world.setBlockState(source, Blocks.HOPPER.getDefaultState());
            world.setBlockState(target, Blocks.HOPPER.getDefaultState());
            TileEntityHopper hopper = (TileEntityHopper) world.getTileEntity(target);
            DualityInterface medium = DispatchFixture.interfaceFacing(world.getTileEntity(source), EnumSet.of(EnumFacing.EAST));
            ICraftingPatternDetails pattern = DispatchFixture.pattern();
            InventoryCrafting table = new InventoryCrafting(new ContainerNull(), 3, 3);
            table.setInventorySlotContents(0, new ItemStack(Blocks.IRON_ORE));
            LegacyDeliveryEndpoint expected = new LegacyDeliveryEndpoint(Integer.toString(world.provider.getDimension()),
                    target.getX(), target.getY(), target.getZ());
            DispatchFixture.verify(medium, pattern, () -> medium.pushPattern(pattern, table), expected);
            if (hopper == null || hopper.getStackInSlot(0).getItem() != new ItemStack(Blocks.IRON_ORE).getItem()) {
                throw new IllegalStateException("AE2 did not insert the actual item at the captured endpoint");
            }
        } finally {
            world.setBlockToAir(source);
            world.setBlockToAir(target);
        }
        System.out.println("Lattice legacy loaded interface dispatch scenarios passed");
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
