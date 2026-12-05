package dev.ae2lattice.server;

import java.lang.reflect.Field;

import gregtech.api.capability.impl.AbstractRecipeLogic;
import gregtech.api.metatileentity.MetaTileEntity;
import gregtech.api.metatileentity.interfaces.IGregTechTileEntity;
import gregtech.api.metatileentity.multiblock.MultiblockControllerBase;
import gregtech.common.metatileentities.multi.multiblockpart.MetaTileEntityMultiblockPart;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

/** Reads the single, server-side part association in GTCEu 2.8.10-beta. */
final class LegacyGregTechProbe {
    @Nullable
    static LegacyMachineReading read(TileEntity endpointTile, LegacyDeliveryEndpoint endpoint) {
        if (!(endpointTile instanceof IGregTechTileEntity)) return null;
        MetaTileEntity machine = ((IGregTechTileEntity) endpointTile).getMetaTileEntity();
        if (machine == null || !machine.isValid()) return null;
        if (machine instanceof MetaTileEntityMultiblockPart) {
            machine = controller((MetaTileEntityMultiblockPart) machine);
        }
        if (machine == null) return null;
        if (machine instanceof MultiblockControllerBase
                && !((MultiblockControllerBase) machine).isStructureFormed()) return null;
        AbstractRecipeLogic logic = machine.getRecipeLogic();
        if (logic == null) return null;
        BlockPos pos = machine.getPos();
        LegacyDeliveryEndpoint location = new LegacyDeliveryEndpoint(endpoint.dimension, pos.getX(), pos.getY(), pos.getZ());
        return new LegacyMachineReading(location, logic.isActive(), logic.isWorkingEnabled(),
                logic.getProgress(), logic.getMaxProgress());
    }

    @Nullable
    private static MultiblockControllerBase controller(MetaTileEntityMultiblockPart part) {
        Field association = Association.CONTROLLER;
        if (association == null) return null;
        try {
            MultiblockControllerBase controller = (MultiblockControllerBase) association.get(part);
            if (controller == null || !controller.isValid()) return null;
            World world = part.getWorld();
            if (world == null || world != controller.getWorld()) return null;
            BlockPos pos = controller.getPos();
            if (!world.isBlockLoaded(pos, false)) return null;
            TileEntity tile = world.getTileEntity(pos);
            return tile instanceof IGregTechTileEntity
                    && ((IGregTechTileEntity) tile).getMetaTileEntity() == controller
                    && controller.getMultiblockParts().contains(part) ? controller : null;
        } catch (IllegalAccessException ignored) {
            return null;
        }
    }

    private static final class Association {
        private static final Field CONTROLLER = resolve();

        @Nullable
        private static Field resolve() {
            try {
                Field field = MetaTileEntityMultiblockPart.class.getDeclaredField("controllerTile");
                if (field.getType() != MultiblockControllerBase.class) return null;
                field.setAccessible(true);
                return field;
            } catch (ReflectiveOperationException | RuntimeException ignored) {
                return null;
            }
        }
    }

    private LegacyGregTechProbe() {}
}
