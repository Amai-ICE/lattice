package dev.ae2lattice.mixin.legacy;

import java.util.LinkedHashMap;
import java.util.Map;

import appeng.api.config.Actionable;
import dev.ae2lattice.server.LegacyCpuAccess;
import dev.ae2lattice.server.LegacyCpuAccounting;
import dev.ae2lattice.server.LegacyDeliveryEndpoint;
import dev.ae2lattice.server.LegacyJobSnapshot;
import dev.ae2lattice.server.LegacyTaskProgress;
import appeng.api.networking.crafting.ICraftingLink;
import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.api.networking.security.IActionSource;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IAEStack;
import appeng.api.storage.data.IItemList;
import appeng.crafting.CraftingLink;
import appeng.crafting.MECraftingInventory;
import appeng.me.cluster.implementations.CraftingCPUCluster;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = CraftingCPUCluster.class, remap = false)
abstract class LegacyCraftingCpuMixin implements LegacyCpuAccess {
    @Shadow
    private IItemList<IAEItemStack> waitingFor;

    @Shadow private boolean isComplete;
    @Shadow private IAEItemStack finalOutput;
    @Shadow private Map<ICraftingPatternDetails, ?> tasks;
    @Shadow public abstract long getElapsedTime();

    @Unique
    private LegacyCpuAccounting ae2lattice$ledger;

    @Override
    public void ae2lattice$recordDelivery(ICraftingPatternDetails pattern, LegacyDeliveryEndpoint endpoint) {
        ae2lattice$activeLedger().recordDelivery(pattern, endpoint);
    }

    @Override
    public LegacyJobSnapshot ae2lattice$snapshot() {
        if (isComplete) return null;
        Map<ICraftingPatternDetails, Long> remainingRuns = new LinkedHashMap<>();
        tasks.forEach((pattern, progress) ->
                remainingRuns.put(pattern, ((LegacyTaskProgress) progress).ae2lattice$remainingRuns()));
        return ae2lattice$activeLedger().snapshot(remainingRuns, getElapsedTime(), finalOutput);
    }

    @Inject(method = "submitJob", at = @At("RETURN"))
    private void ae2lattice$startJob(CallbackInfoReturnable<ICraftingLink> callback) {
        if (callback.getReturnValue() != null) ae2lattice$ledger = new LegacyCpuAccounting();
    }

    // Both AE2 versions add actual pattern outputs and container items to the CPU waiting list
    // after accepting the push. Record those two sites, including AE2UEL's condensed outputs.
    @WrapOperation(method = "executeCrafting", require = 2, at = @At(value = "INVOKE",
            target = "Lappeng/api/storage/data/IItemList;add(Lappeng/api/storage/data/IAEStack;)V"))
    private void ae2lattice$recordExpected(IItemList<IAEItemStack> list, IAEStack<?> stack,
            Operation<Void> original, @Local ICraftingPatternDetails details) {
        IAEItemStack item = ((IAEItemStack) stack).copy();
        LegacyCpuAccounting ledger = ae2lattice$activeLedger();
        original.call(list, stack);
        ledger.expect(details, item);
    }

    @Inject(method = "injectItems", at = @At("HEAD"))
    private void ae2lattice$beginReturn(IAEItemStack input, Actionable mode, IActionSource source,
            CallbackInfoReturnable<IAEItemStack> callback,
            @Share("return") LocalRef<LegacyCpuAccounting.Return> returning) {
        if (input != null && mode == Actionable.MODULATE && !isComplete && input.getStackSize() > 0) {
            returning.set(ae2lattice$activeLedger().beginReturn(input));
        }
    }

    @WrapOperation(method = "injectItems", require = 2, at = @At(value = "INVOKE",
            target = "Lappeng/me/cluster/implementations/CraftingCPUCluster;postCraftingStatusChange(Lappeng/api/storage/data/IAEItemStack;)V"))
    private void ae2lattice$recordRetirement(CraftingCPUCluster cpu, IAEItemStack change, Operation<Void> original,
            @Share("return") LocalRef<LegacyCpuAccounting.Return> returning) {
        LegacyCpuAccounting.Return receipt = returning.get();
        if (receipt != null) receipt.retire(-change.getStackSize());
        original.call(cpu, change);
    }

    @WrapOperation(method = "injectItems", require = 4, at = @At(value = "INVOKE",
            target = "Lappeng/crafting/CraftingLink;injectItems(Lappeng/api/storage/data/IAEItemStack;Lappeng/api/config/Actionable;)Lappeng/api/storage/data/IAEItemStack;"))
    private IAEItemStack ae2lattice$recordFinal(CraftingLink link, IAEItemStack offered, Actionable mode,
            Operation<IAEItemStack> original, @Share("return") LocalRef<LegacyCpuAccounting.Return> returning) {
        long offeredAmount = offered.getStackSize();
        IAEItemStack remainder = original.call(link, offered, mode);
        LegacyCpuAccounting.Return receipt = returning.get();
        if (receipt != null) receipt.accept(offeredAmount, remainder);
        return remainder;
    }

    @WrapOperation(method = "injectItems", require = 2, at = @At(value = "INVOKE",
            target = "Lappeng/crafting/MECraftingInventory;injectItems(Lappeng/api/storage/data/IAEItemStack;Lappeng/api/config/Actionable;Lappeng/api/networking/security/IActionSource;)Lappeng/api/storage/data/IAEItemStack;"))
    private IAEItemStack ae2lattice$recordIntermediate(MECraftingInventory inventory, IAEItemStack offered,
            Actionable mode, IActionSource source, Operation<IAEItemStack> original,
            @Share("return") LocalRef<LegacyCpuAccounting.Return> returning) {
        long offeredAmount = offered.getStackSize();
        IAEItemStack remainder = original.call(inventory, offered, mode, source);
        LegacyCpuAccounting.Return receipt = returning.get();
        if (receipt != null) receipt.accept(offeredAmount, remainder);
        return remainder;
    }

    @Inject(method = "injectItems", at = @At("RETURN"))
    private void ae2lattice$settle(IAEItemStack input, Actionable mode, IActionSource source,
            CallbackInfoReturnable<IAEItemStack> callback, @Share("return") LocalRef<LegacyCpuAccounting.Return> returning) {
        LegacyCpuAccounting.Return receipt = returning.get();
        if (receipt != null) receipt.settle();
    }

    @Unique
    private LegacyCpuAccounting ae2lattice$activeLedger() {
        if (ae2lattice$ledger == null) {
            ae2lattice$ledger = new LegacyCpuAccounting();
            for (IAEItemStack waiting : waitingFor) {
                ae2lattice$ledger.restoreOutstanding(waiting);
            }
        }
        return ae2lattice$ledger;
    }

    @Inject(method = {"completeJob", "cancel"}, at = @At("RETURN"))
    private void ae2lattice$clearLedger(CallbackInfo callback) {
        ae2lattice$ledger = null;
    }
}
