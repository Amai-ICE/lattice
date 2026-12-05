package dev.ae2lattice.mixin;

import java.util.HashMap;
import java.util.Map;

import appeng.api.config.Actionable;
import appeng.api.crafting.IPatternDetails;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import appeng.crafting.CraftingLink;
import appeng.crafting.execution.CraftingCpuLogic;
import appeng.crafting.execution.ExecutingCraftingJob;
import appeng.crafting.inv.ListCraftingInventory;
import appeng.me.cluster.implementations.CraftingCPUCluster;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.ae2lattice.Lattice;
import dev.ae2lattice.server.JobTrack;
import dev.ae2lattice.server.LatticeTracker;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Observes AE2's pattern pushes and output acceptance. */
@Mixin(value = CraftingCpuLogic.class, remap = false)
public abstract class CraftingCpuLogicMixin {
    @Shadow
    @Final
    CraftingCPUCluster cluster;

    @Shadow
    private ExecutingCraftingJob job;

    @WrapOperation(method = "executeCrafting", at = @At(value = "INVOKE",
            target = "Lappeng/api/networking/crafting/ICraftingProvider;pushPattern(Lappeng/api/crafting/IPatternDetails;[Lappeng/api/stacks/KeyCounter;)Z"))
    private boolean ae2lattice$observePush(ICraftingProvider provider, IPatternDetails details, KeyCounter[] inputs,
            Operation<Boolean> original, @Local(ordinal = 0) KeyCounter expectedOutputs
            //? if >=1.20 {
            , @Local(ordinal = 1) KeyCounter expectedContainers
            //?}
    ) {
        var accepted = new HashMap<AEKey, Long>();
        try {
            for (var batch : inputs) {
                if (batch != null) ae2lattice$addAmounts(accepted, batch);
            }
        } catch (RuntimeException ignored) {
            accepted.clear();
        }
        boolean pushed = original.call(provider, details, inputs);
        if (pushed) {
            try {
                var expected = new HashMap<AEKey, Long>();
                ae2lattice$addAmounts(expected, expectedOutputs);
                //? if >=1.20 {
                ae2lattice$addAmounts(expected, expectedContainers);
                //?}
                LatticeTracker.onPush(cluster, details, provider, Map.copyOf(accepted), expected);
            } catch (Throwable t) {
                Lattice.LOG.debug("Lattice: failed to record push", t);
            }
        }
        return pushed;
    }

    private static void ae2lattice$addAmounts(Map<AEKey, Long> amounts, KeyCounter batch) {
        for (var entry : batch) {
            if (entry.getLongValue() > 0) amounts.merge(entry.getKey(), entry.getLongValue(), Long::sum);
        }
    }

    /** AE2 is finishing the job (success = crafted everything, false = cancelled). Just take a note. */
    @Inject(method = "finishJob", at = @At("HEAD"))
    private void ae2lattice$observeFinish(boolean success, CallbackInfo ci) {
        if (job == null) return;
        try {
            var ja = (ExecutingCraftingJobAccessor) job;
            long elapsed = ((CraftingCpuLogic) (Object) this).getElapsedTimeTracker().getElapsedTime();
            LatticeTracker.onFinish(cluster, success, ja.ae2lattice$getFinalOutput(),
                    ja.ae2lattice$getRemainingAmount(), elapsed);
        } catch (Throwable t) {
            Lattice.LOG.debug("Lattice: failed to record job finish", t);
        }
    }

    @Inject(method = "insert", at = @At("HEAD"))
    private void ae2lattice$captureReceivingJob(AEKey what, long amount, Actionable mode,
            CallbackInfoReturnable<Long> cir, @Share("receivingJob") LocalRef<JobTrack> receivingJob) {
        if (mode != Actionable.MODULATE || what == null || job == null || amount <= 0) return;
        try {
            // Capture the job before AE2 debits waitingFor or finishes it.
            receivingJob.set(LatticeTracker.get(cluster));
        } catch (Throwable t) {
            Lattice.LOG.debug("Lattice: failed to capture receiving job", t);
        }
    }

    @WrapOperation(method = "insert", at = @At(value = "INVOKE",
            target = "Lappeng/crafting/CraftingLink;insert(Lappeng/api/stacks/AEKey;JLappeng/api/config/Actionable;)J"))
    private long ae2lattice$observeFinalOutput(CraftingLink link, AEKey key, long amount, Actionable mode,
            Operation<Long> original, @Share("receivingJob") LocalRef<JobTrack> receivingJob) {
        long accepted = original.call(link, key, amount, mode);
        // AE2 debits the full clamped amount even if the requester rejects part of it.
        ae2lattice$settle(receivingJob.get(), key, amount, accepted);
        return accepted;
    }

    @WrapOperation(method = "insert", at = @At(value = "INVOKE",
            target = "Lappeng/crafting/inv/ListCraftingInventory;insert(Lappeng/api/stacks/AEKey;JLappeng/api/config/Actionable;)V"))
    private void ae2lattice$observeIntermediateOutput(ListCraftingInventory inventory, AEKey key, long amount,
            Actionable mode, Operation<Void> original, @Share("receivingJob") LocalRef<JobTrack> receivingJob) {
        original.call(inventory, key, amount, mode);
        ae2lattice$settle(receivingJob.get(), key, amount, amount);
    }

    private static void ae2lattice$settle(JobTrack track, AEKey key, long retired, long accepted) {
        if (track == null) return;
        try {
            track.onReturn(key, retired, accepted);
        } catch (Throwable t) {
            Lattice.LOG.debug("Lattice: failed to record return", t);
        }
    }
}
