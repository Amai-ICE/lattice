package dev.ae2lattice.server;

import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityFurnace;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.ModContainer;
import org.jetbrains.annotations.Nullable;

public final class LegacyCleanroomMachineProbe {
    @Nullable
    public static LegacyMachineReading read(World world, LegacyDeliveryEndpoint endpoint) {
        if (!Integer.toString(world.provider.getDimension()).equals(endpoint.dimension)) return null;
        BlockPos pos = new BlockPos(endpoint.x, endpoint.y, endpoint.z);
        if (!world.isBlockLoaded(pos, false)) return null;
        TileEntity tile = world.getTileEntity(pos);
        if (tile == null || tile.isInvalid()) return null;
        if (tile instanceof TileEntityFurnace) {
            TileEntityFurnace furnace = (TileEntityFurnace) tile;
            int progress = furnace.getField(2);
            return new LegacyMachineReading(endpoint, furnace.isBurning() && progress > 0, true,
                    progress, furnace.getField(3));
        }
        return GregTechSupport.ENABLED ? LegacyGregTechProbe.read(tile, endpoint) : null;
    }

    private static final class GregTechSupport {
        private static final boolean ENABLED = available();

        private static boolean available() {
            ModContainer gregTech = Loader.instance().getIndexedModList().get("gregtech");
            return gregTech != null && "2.8.10-beta".equals(gregTech.getVersion());
        }
    }

    private LegacyCleanroomMachineProbe() {}
}
