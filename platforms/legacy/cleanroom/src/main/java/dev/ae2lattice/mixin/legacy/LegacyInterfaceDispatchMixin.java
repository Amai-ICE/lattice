package dev.ae2lattice.mixin.legacy;

import appeng.helpers.DualityInterface;
import com.llamalad7.mixinextras.sugar.Local;
import dev.ae2lattice.server.LegacyDeliveryCapture;
import dev.ae2lattice.server.LegacyDeliveryEndpoint;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = DualityInterface.class, remap = false)
abstract class LegacyInterfaceDispatchMixin {
    @Inject(method = "pushPattern", require = 3, at = {@At(value = "RETURN", ordinal = 2), @At(value = "RETURN", ordinal = 3), @At(value = "RETURN", ordinal = 4)})
    private void ae2lattice$captureEndpoint(CallbackInfoReturnable<Boolean> callback,
            @Local(name = "te") TileEntity target) {
        if (target == null || target.getWorld() == null) return;
        BlockPos position = target.getPos();
        LegacyDeliveryCapture.accepted(this, new LegacyDeliveryEndpoint(Integer.toString(target.getWorld().provider.getDimension()),
                position.getX(), position.getY(), position.getZ()));
    }
}
