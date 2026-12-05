package dev.ae2lattice.mixin.legacy;

import appeng.api.networking.crafting.ICraftingMedium;
import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.me.cluster.implementations.CraftingCPUCluster;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.ae2lattice.server.LegacyCpuAccess;
import dev.ae2lattice.server.LegacyDeliveryCapture;
import net.minecraft.inventory.CraftingInventory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = CraftingCPUCluster.class, remap = false)
abstract class LegacyCpuDispatchMixin {
    @WrapOperation(method = "executeCrafting", at = @At(value = "INVOKE",
            target = "Lappeng/api/networking/crafting/ICraftingMedium;pushPattern(Lappeng/api/networking/crafting/ICraftingPatternDetails;Lnet/minecraft/inventory/CraftingInventory;)Z"))
    private boolean ae2lattice$captureDispatch(ICraftingMedium medium, ICraftingPatternDetails details,
            CraftingInventory inputs, Operation<Boolean> original) {
        try (LegacyDeliveryCapture capture = new LegacyDeliveryCapture(medium)) {
            boolean pushed = original.call(medium, details, inputs);
            if (pushed && capture.endpoint() != null) {
                ((LegacyCpuAccess) this).ae2lattice$recordDelivery(details, capture.endpoint());
            }
            return pushed;
        }
    }
}
