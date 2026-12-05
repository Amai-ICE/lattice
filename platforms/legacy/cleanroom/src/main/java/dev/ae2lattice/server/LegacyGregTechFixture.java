package dev.ae2lattice.server;

import java.lang.reflect.Field;
import java.util.List;

import gregtech.api.metatileentity.MetaTileEntityHolder;
import gregtech.api.metatileentity.multiblock.MultiblockControllerBase;
import gregtech.common.metatileentities.MetaTileEntities;
import gregtech.common.metatileentities.multi.multiblockpart.MetaTileEntityMultiblockPart;
import net.minecraft.block.Block;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;

public final class LegacyGregTechFixture {
    /** Exercises real holders and machine reads in a disposable server world. */
    public static void verify(WorldServer world) {
        BlockPos controllerPos = world.getSpawnPoint().up(24);
        BlockPos busPos = controllerPos.east();
        if (!world.isBlockLoaded(controllerPos) || !world.isBlockLoaded(busPos)
                || !world.isAirBlock(controllerPos) || !world.isAirBlock(busPos)) {
            throw new IllegalStateException("GregTech fixture requires two empty loaded positions");
        }
        String dimension = Integer.toString(world.provider.getDimension());
        LegacyDeliveryEndpoint endpoint = new LegacyDeliveryEndpoint(dimension, busPos.getX(), busPos.getY(), busPos.getZ());
        try {
            Block machine = Block.getBlockFromName("gregtech:machine");
            require(machine != null, "GregTech machine block was not registered");
            world.setBlockState(controllerPos, machine.getDefaultState());
            world.setBlockState(busPos, machine.getDefaultState());
            MetaTileEntityHolder controllerHolder = (MetaTileEntityHolder) world.getTileEntity(controllerPos);
            MetaTileEntityHolder busHolder = (MetaTileEntityHolder) world.getTileEntity(busPos);
            MultiblockControllerBase controller = (MultiblockControllerBase) controllerHolder
                    .setMetaTileEntity(MetaTileEntities.ELECTRIC_BLAST_FURNACE);
            MetaTileEntityMultiblockPart bus = (MetaTileEntityMultiblockPart) busHolder
                    .setMetaTileEntity(MetaTileEntities.ITEM_IMPORT_BUS[0]);
            require(LegacyCleanroomMachineProbe.read(world, endpoint) == null, "unattached bus exposed as machine");

            // Seed the state that the actual pattern matcher records after formation.
            field("structureFormed").setBoolean(controller, true);
            bus.addToMultiBlock(controller);
            require(LegacyCleanroomMachineProbe.read(world, endpoint) == null, "association lacked reverse membership");
            List<?> parts = (List<?>) field("multiblockParts").get(controller);
            addPart(parts, bus);
            LegacyMachineReading reading = LegacyCleanroomMachineProbe.read(world, endpoint);
            require(reading != null && reading.machine.x == controllerPos.getX()
                    && reading.machine.y == controllerPos.getY() && reading.machine.z == controllerPos.getZ(),
                    "formed controller was not resolved");
            require(!reading.active && reading.enabled, "idle controller state was not observed");

            controller.invalidateStructure();
            require(LegacyCleanroomMachineProbe.read(world, endpoint) == null, "invalidated controller was reported");
            world.setBlockToAir(controllerPos);
            require(LegacyCleanroomMachineProbe.read(world, endpoint) == null, "removed controller was reported");
            System.out.println("Lattice legacy GregTech loaded-holder scenarios passed");
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Failed to seed GregTech fixture membership", exception);
        } finally {
            world.setBlockToAir(busPos);
            world.setBlockToAir(controllerPos);
        }
    }

    @SuppressWarnings("unchecked")
    private static void addPart(List<?> parts, MetaTileEntityMultiblockPart bus) {
        ((List<MetaTileEntityMultiblockPart>) parts).add(bus);
    }

    private static Field field(String name) throws NoSuchFieldException {
        Field field = MultiblockControllerBase.class.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    private static void require(boolean condition, String diagnostic) {
        if (!condition) throw new IllegalStateException(diagnostic);
    }

    private LegacyGregTechFixture() {}
}
