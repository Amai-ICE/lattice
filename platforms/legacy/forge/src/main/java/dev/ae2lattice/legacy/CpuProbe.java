package dev.ae2lattice.legacy;

import appeng.crafting.CraftingLink;
import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.container.ContainerNull;
import appeng.helpers.DualityInterface;
import java.util.EnumSet;
import appeng.me.cluster.implementations.CraftingCPUCluster;
import appeng.tile.crafting.CraftingTileEntity;
import appeng.util.item.AEItemStack;
import dev.ae2lattice.server.LegacyDeliveryEndpoint;
import dev.ae2lattice.server.LegacyForgeMachineProbe;
import dev.ae2lattice.server.LegacyMachineReading;
import net.minecraft.block.AbstractFurnaceBlock;
import net.minecraft.block.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.inventory.CraftingInventory;
import net.minecraft.tileentity.HopperTileEntity;
import net.minecraft.util.Direction;
import net.minecraft.item.Items;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.tileentity.TileEntityType;
import net.minecraft.tileentity.AbstractFurnaceTileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.event.server.FMLServerStartedEvent;
import appeng.container.me.crafting.CraftingCPUContainer;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod("ae2latticelegacyprobe")
public final class CpuProbe {
    public CpuProbe() {
        ForgeSnapshotChannel.register();
        MinecraftForge.EVENT_BUS.addListener(this::checkReturns);
        FMLJavaModLoadingContext.get().getModEventBus().addListener(this::check);
    }

    private void checkReturns(FMLServerStartedEvent event) {
        if (Boolean.getBoolean("ae2lattice.testLegacyDispatch")) {
            verifyDispatch(event.getServer().overworld());
        }
        if (Boolean.getBoolean("ae2lattice.testLegacyFurnace")) {
            verifyFurnace(event.getServer().overworld());
        }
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

    private static void verifyFurnace(ServerWorld world) {
        BlockPos pos = world.getSharedSpawnPos().above(24);
        if (!world.hasChunkAt(pos) || !world.isEmptyBlock(pos)) {
            throw new IllegalStateException("Furnace fixture requires an empty loaded position");
        }
        LegacyDeliveryEndpoint endpoint = new LegacyDeliveryEndpoint(world.dimension().location().toString(),
                pos.getX(), pos.getY(), pos.getZ());
        try {
            world.setBlockAndUpdate(pos, Blocks.FURNACE.defaultBlockState().setValue(AbstractFurnaceBlock.LIT, true));
            AbstractFurnaceTileEntity furnace = (AbstractFurnaceTileEntity) world.getBlockEntity(pos);
            if (furnace == null) throw new IllegalStateException("Missing placed furnace");
            furnace.dataAccess.set(2, 12);
            furnace.dataAccess.set(3, 200);
            LegacyMachineReading reading = LegacyForgeMachineProbe.read(world, endpoint);
            if (reading == null || !reading.active || reading.progress != 12 || reading.maxProgress != 200) {
                throw new IllegalStateException("Furnace progress was not observed");
            }
        } finally {
            world.removeBlock(pos, false);
        }
        if (LegacyForgeMachineProbe.read(world, endpoint) != null) {
            throw new IllegalStateException("Removed furnace was reported");
        }
        System.out.println("Lattice legacy Forge furnace scenarios passed");
    }

    private static void verifyDispatch(ServerWorld world) {
        BlockPos source = world.getSharedSpawnPos().above(26);
        BlockPos target = source.east();
        if (!(world.hasChunkAt(source) && world.hasChunkAt(target) && world.isEmptyBlock(source) && world.isEmptyBlock(target))) {
            throw new IllegalStateException("Dispatch fixture requires two empty loaded positions");
        }
        try {
            world.setBlockAndUpdate(source, Blocks.HOPPER.defaultBlockState());
            world.setBlockAndUpdate(target, Blocks.HOPPER.defaultBlockState());
            HopperTileEntity hopper = (HopperTileEntity) world.getBlockEntity(target);
            DualityInterface medium = DispatchFixture.interfaceFacing(world.getBlockEntity(source), EnumSet.of(Direction.EAST));
            ICraftingPatternDetails pattern = DispatchFixture.pattern();
            CraftingInventory table = new CraftingInventory(new ContainerNull(), 3, 3);
            table.setItem(0, new ItemStack(Blocks.IRON_ORE));
            LegacyDeliveryEndpoint expected = new LegacyDeliveryEndpoint(world.dimension().location().toString(),
                    target.getX(), target.getY(), target.getZ());
            DispatchFixture.verify(medium, pattern, () -> medium.pushPattern(pattern, table), expected);
            if (hopper == null || hopper.getItem(0).getItem() != new ItemStack(Blocks.IRON_ORE).getItem()) {
                throw new IllegalStateException("AE2 did not insert the actual item at the captured endpoint");
            }
        } finally {
            world.removeBlock(source, false);
            world.removeBlock(target, false);
        }
        System.out.println("Lattice legacy loaded interface dispatch scenarios passed");
    }

    private void check(FMLCommonSetupEvent event) {
        ProbeAssertions.verifyMixins(CraftingCPUContainer.class);
    }
}
