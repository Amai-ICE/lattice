package dev.ae2lattice.server;

import net.minecraft.block.AbstractFurnaceBlock;
import net.minecraft.block.BlockState;
import net.minecraft.tileentity.AbstractFurnaceTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.server.ServerWorld;
import org.jetbrains.annotations.Nullable;

public final class LegacyForgeMachineProbe {
    @Nullable
    public static LegacyMachineReading read(ServerWorld world, LegacyDeliveryEndpoint endpoint) {
        if (!world.dimension().location().toString().equals(endpoint.dimension)) return null;
        BlockPos pos = new BlockPos(endpoint.x, endpoint.y, endpoint.z);
        if (!world.hasChunkAt(pos)) return null;
        TileEntity tile = world.getBlockEntity(pos);
        if (!(tile instanceof AbstractFurnaceTileEntity) || tile.isRemoved()) return null;
        AbstractFurnaceTileEntity furnace = (AbstractFurnaceTileEntity) tile;
        BlockState state = furnace.getBlockState();
        if (!state.hasProperty(AbstractFurnaceBlock.LIT)) return null;
        int progress = furnace.dataAccess.get(2);
        return new LegacyMachineReading(endpoint, state.getValue(AbstractFurnaceBlock.LIT) && progress > 0,
                true, progress, furnace.dataAccess.get(3));
    }

    private LegacyForgeMachineProbe() {}
}
