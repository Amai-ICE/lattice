package dev.ae2lattice.server;

import java.util.List;
import java.util.Map;

import com.google.common.collect.ImmutableSet;
import org.jetbrains.annotations.Nullable;

import appeng.api.config.Actionable;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.networking.IGridNode;
import appeng.api.networking.crafting.ICraftingLink;
import appeng.api.networking.crafting.ICraftingRequester;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.blockentity.crafting.CraftingBlockEntity;
import appeng.blockentity.crafting.PatternProviderBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.crafting.CraftingPlan;
import appeng.helpers.externalstorage.GenericStackInv;
//? if >=1.20 {
import appeng.helpers.patternprovider.PatternProviderLogic;
//?} else {
/*
import appeng.helpers.iface.PatternProviderLogic;
*///?}
import appeng.me.cluster.implementations.CraftingCPUCluster;
import appeng.me.service.CraftingService;
import dev.ae2lattice.mixin.CraftingServiceAccessor;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
//? if >=1.21 {
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
//?} else {
/*
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
*///?}

@GameTestHolder("ae2lattice")
@PrefixGameTestTemplate(false)
public class CraftingReturnsGameTest {
    @GameTest(template = "crafting_returns")
    public static void sharedProvider(GameTestHelper test) {
        exercise(test, false, 10);
    }

    @GameTest(template = "crafting_returns")
    public static void separateProviders(GameTestHelper test) {
        exercise(test, true, 10);
    }

    @GameTest(template = "crafting_returns")
    public static void sharedProviderWithRejection(GameTestHelper test) {
        exercise(test, false, 4);
    }

    @GameTest(template = "crafting_returns")
    public static void separateProvidersWithRejection(GameTestHelper test) {
        exercise(test, true, 4);
    }

    @GameTest(template = "crafting_returns")
    public static void sharedProviderTerminalRequests(GameTestHelper test) {
        exercise(test, false, null);
    }

    @GameTest(template = "crafting_returns")
    public static void separateProviderTerminalRequests(GameTestHelper test) {
        exercise(test, true, null);
    }

    private static void exercise(GameTestHelper test, boolean separateProviders, @Nullable Integer firstCapacity) {
        var center = new BlockPos(3, 1, 3);
        var north = center.north();
        var south = center.south();
        test.setBlock(center, AEBlocks.CREATIVE_ENERGY_CELL.block());
        test.setBlock(center.west(), AEBlocks.CRAFTING_STORAGE_1K.block());
        test.setBlock(center.east(), AEBlocks.CRAFTING_STORAGE_1K.block());
        test.setBlock(north, AEBlocks.PATTERN_PROVIDER.block());
        test.setBlock(north.north(), Blocks.CHEST);
        if (separateProviders) {
            test.setBlock(south, AEBlocks.PATTERN_PROVIDER.block());
            test.setBlock(south.south(), Blocks.CHEST);
        }

        test.runAfterDelay(30, () -> {
            var westCpu = ((CraftingBlockEntity) test.getBlockEntity(center.west())).getCluster();
            var eastCpu = ((CraftingBlockEntity) test.getBlockEntity(center.east())).getCluster();
            var northBlock = (PatternProviderBlockEntity) test.getBlockEntity(north);
            var firstProvider = northBlock.getLogic();
            var secondProvider = separateProviders
                    ? ((PatternProviderBlockEntity) test.getBlockEntity(south)).getLogic() : firstProvider;
            var grid = northBlock.getActionableNode().getGrid();
            require(test, westCpu.getGrid() == grid && eastCpu.getGrid() == grid, "both CPUs share the provider grid");
            var service = (CraftingService) grid.getCraftingService();
            var cpus = ((CraftingServiceAccessor) service).ae2lattice$getCpus().stream().toList();
            require(test, cpus.size() == 2, "AE2 has registered both CPUs");
            var firstCpu = cpus.get(0);
            var secondCpu = cpus.get(1);

            var raw = AEItemKey.of(Items.RAW_IRON);
            var iron = AEItemKey.of(Items.IRON_INGOT);
            var slag = AEItemKey.of(Items.FLINT);
            var stock = new GenericStackInv(() -> {}, 1);
            stock.setStack(0, new GenericStack(raw, 2));
            grid.getStorageService().addGlobalStorageProvider(mounts -> mounts.mount(stock));
            var output = new GenericStack(iron, 10);
            //? if >=1.21 {
            var encoded = PatternDetailsHelper.encodeProcessingPattern(List.of(new GenericStack(raw, 1)),
                    List.of(output, new GenericStack(slag, 1)));
            //?} else {
            /*
            var encoded = PatternDetailsHelper.encodeProcessingPattern(new GenericStack[]{new GenericStack(raw, 1)},
                    new GenericStack[]{output, new GenericStack(slag, 1)});
            *///?}
            firstProvider.getPatternInv().setItemDirect(0, encoded.copy());
            var pattern = firstProvider.getAvailablePatterns().get(0);
            var ingredients = new KeyCounter();
            ingredients.add(raw, 1);
            var plan = new CraftingPlan(output, 1, false, false, ingredients,
                    new KeyCounter(), new KeyCounter(), Map.of(pattern, 1L));
            var firstRequester = firstCapacity == null ? null : new Requester(northBlock.getActionableNode(), firstCapacity);
            var secondRequester = firstCapacity == null ? null : new Requester(northBlock.getActionableNode(), 10);
            submit(test, firstCpu, service, plan, firstRequester);
            if (separateProviders) {
                firstProvider.getPatternInv().setItemDirect(0, ItemStack.EMPTY);
                secondProvider.getPatternInv().setItemDirect(0, encoded.copy());
            }
            submit(test, secondCpu, service, plan, secondRequester);

            var firstJob = LatticeTracker.get(firstCpu);
            var secondJob = LatticeTracker.get(secondCpu);
            var firstStep = firstJob.patterns.get(pattern);
            var secondStep = secondJob.patterns.get(pattern);
            require(test, firstJob != secondJob && firstStep != secondStep
                    && firstJob.outputs.outstanding(firstStep, iron) == 10
                    && secondJob.outputs.outstanding(secondStep, iron) == 10, "one observed push per job");

            if (firstCapacity == null) {
                // The crafting terminal submits without an ICraftingRequester. Observe the first physical batch alone.
                giveBack(test, firstCpu, secondProvider, iron, 10);
                var firstFinished = LatticeTracker.lastFinished(firstCpu);
                var secondFinished = LatticeTracker.lastFinished(secondCpu);
                require(test, !firstCpu.isBusy() && !secondCpu.isBusy()
                        && firstFinished != null && firstFinished.success() && firstFinished.remaining() == 0
                        && secondFinished != null && secondFinished.success() && secondFinished.remaining() == 0,
                        "AE2 reports both terminal requests complete after the first batch");
                require(test, stock.getAmount(0) == 10 && iron.equals(stock.getKey(0)),
                        "network storage received only the ten returned ingots");
                require(test, firstJob.outputs.received(iron) == 0 && secondJob.outputs.received(iron) == 0
                        && returnedEvents(firstJob, firstStep, iron) == 0
                        && returnedEvents(secondJob, secondStep, iron) == 0,
                        "neither CPU reported direct acceptance and Lattice recorded no receipt");
                test.succeed();
                return;
            }

            service.insertIntoCpus(iron, 6, Actionable.SIMULATE);
            require(test, firstJob.outputs.received(iron) == 0 && secondJob.outputs.received(iron) == 0
                    && firstJob.outputs.outstanding(firstStep, iron) == 10, "simulation leaves the ledger unchanged");

            // The second provider can return into the first CPU because both are on the same grid.
            giveBack(test, firstCpu, secondProvider, slag, 1);
            require(test, firstJob.outputs.received(firstStep, slag) == 1
                    && secondJob.outputs.received(slag) == 0
                    && firstJob.outputs.outstanding(firstStep, iron) == 10, "intermediate output is isolated by key");

            giveBack(test, firstCpu, secondProvider, iron, 6);
            long firstAccepted = Math.min(firstCapacity, 6);
            long secondAccepted = 6 - firstAccepted;
            require(test, firstRequester.received == firstAccepted && secondRequester.received == secondAccepted
                    && firstJob.outputs.received(firstStep, iron) == firstAccepted
                    && secondJob.outputs.received(secondStep, iron) == secondAccepted
                    && firstJob.outputs.outstanding(firstStep, iron) == 4
                    && secondJob.outputs.outstanding(secondStep, iron) == 10 - secondAccepted,
                    "one return credits only the acceptance reported by each CPU");

            giveBack(test, firstCpu, firstProvider, iron, 4);
            require(test, !firstCpu.isBusy() && firstJob.outputs.received(iron) == firstCapacity
                    && firstJob.outputs.outstanding(firstStep, iron) == 0
                    && secondJob.outputs.received(iron) == 10 - firstCapacity,
                    "the first job completes and any rejected quantity goes to the next CPU");
            giveBack(test, secondCpu, firstProvider, slag, 1);
            giveBack(test, secondCpu, firstProvider, iron, firstCapacity);
            require(test, !secondCpu.isBusy() && secondJob.outputs.outstanding(secondStep, iron) == 0
                    && secondJob.outputs.received(secondStep, slag) == 1
                    && firstJob.outputs.received(iron) + secondJob.outputs.received(iron) == 10 + firstCapacity
                    && firstJob.outputs.received(iron) == firstRequester.received
                    && secondJob.outputs.received(iron) == secondRequester.received,
                    "each job retains its actual accepted quantities through completion");
            require(test, returnedEvents(firstJob, firstStep, iron) == firstCapacity
                    && returnedEvents(secondJob, secondStep, iron) == 10, "return events contain only accepted output");
            test.succeed();
        });
    }

    private static void require(GameTestHelper test, boolean condition, String message) {
        if (!condition) test.fail(message);
    }

    private static long returnedEvents(JobTrack job, PatternTrack step, AEKey key) {
        return job.eventsSince(0).stream()
                .filter(event -> !event.push() && event.patternId() == step.id && key.equals(event.key()))
                .mapToLong(event -> event.amount())
                .sum();
    }

    private static void submit(GameTestHelper test, CraftingCPUCluster cpu, CraftingService service,
            CraftingPlan plan, @Nullable Requester requester) {
        var grid = cpu.getGrid();
        var result = cpu.craftingLogic.trySubmitJob(grid, plan, IActionSource.empty(), requester);
        require(test, result.successful(), "submit crafting job: " + result.errorCode());
        require(test, cpu.craftingLogic.executeCrafting(1, service, grid.getEnergyService(), test.getLevel()) == 1,
                "AE2 pushed the encoded pattern");
    }

    private static void giveBack(GameTestHelper test, CraftingCPUCluster cpu, PatternProviderLogic provider,
            AEKey key, long amount) {
        var returns = provider.getReturnInv();
        returns.setStack(0, new GenericStack(key, amount));
        var storage = cpu.getGrid().getStorageService().getInventory();
        require(test, returns.injectIntoNetwork(storage, IActionSource.empty(), stack -> {})
                && returns.isEmpty(), "AE2 accepted the provider return");
    }

    private static final class Requester implements ICraftingRequester {
        private final IGridNode node;
        private final long capacity;
        private long received;

        private Requester(IGridNode node, long capacity) {
            this.node = node;
            this.capacity = capacity;
        }

        @Override
        public IGridNode getActionableNode() {
            return node;
        }

        @Override
        public ImmutableSet<ICraftingLink> getRequestedJobs() {
            return ImmutableSet.of();
        }

        @Override
        public long insertCraftedItems(ICraftingLink link, AEKey key, long amount, Actionable mode) {
            long accepted = Math.min(amount, capacity - received);
            if (mode == Actionable.MODULATE) received += accepted;
            return accepted;
        }

        @Override
        public void jobStateChange(ICraftingLink link) {}
    }
}
