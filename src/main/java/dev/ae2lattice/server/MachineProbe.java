package dev.ae2lattice.server;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import dev.ae2lattice.net.SnapshotData.InvGroup;
import net.minecraft.world.item.ItemStack;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.entity.BlastFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.SmokerBlockEntity;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

import org.jetbrains.annotations.Nullable;

import dev.ae2lattice.mixin.AbstractFurnaceAccessor;
import dev.ae2lattice.net.SnapshotData.MachineState;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Reads a machine's own state. Only reports what the machine itself knows - no estimates.
 * Read-only: never changes anything.
 */
final class MachineProbe {

    /**
     * @param making    items the machine's current recipe produces (GregTech), empty if unknown
     * @param consuming item currently being processed (furnace input slot), null if unknown
     */
    /** @param recipe the running recipe as two groups ("in", "out"); empty if the machine doesn't expose it */
    /** @param recipeId ID of the recipe the machine is running right now (for showing it in EMI), if known */
    record Reading(MachineState state, int progress, int maxProgress, @Nullable Component reason,
            Set<Item> making, @Nullable Item consuming, List<InvGroup> recipe, @Nullable ResourceLocation recipeId) {
        static final Reading UNLOADED = new Reading(MachineState.UNLOADED, 0, 0, null, Set.of(), null, List.of(), null);
        static final Reading UNKNOWN = new Reading(MachineState.UNKNOWN, 0, 0, null, Set.of(), null, List.of(), null);

        static Reading of(MachineState s, int progress, int max, @Nullable Component reason) {
            return new Reading(s, progress, max, reason, Set.of(), null, List.of(), null);
        }
    }

    private static final Set<String> UNREADABLE = java.util.concurrent.ConcurrentHashMap.newKeySet();

    static Reading probe(@Nullable MinecraftServer server, ResourceKey<Level> dim, BlockPos pos) {
        if (server == null) return Reading.UNKNOWN;
        var level = server.getLevel(dim);
        if (level == null || !level.isLoaded(pos)) return Reading.UNLOADED;
        BlockEntity be = level.getBlockEntity(pos);
        if (be == null) return Reading.UNKNOWN;
        try {
            if (be instanceof AbstractFurnaceBlockEntity furnace) return furnace(furnace);
            if (be instanceof appeng.blockentity.crafting.MolecularAssemblerBlockEntity ma) return assembler(ma);
            var gt = gregtech(be);
            if (gt != null) return gt;
        } catch (Throwable ignored) {
            // an unexpected machine implementation must never break the snapshot
        }
        return Reading.UNKNOWN;
    }

    private static Reading furnace(AbstractFurnaceBlockEntity f) {
        var acc = (AbstractFurnaceAccessor) f;
        int lit = acc.ae2lattice$getLitTime();
        int progress = acc.ae2lattice$getCookingProgress();
        int total = acc.ae2lattice$getCookingTotalTime();
        var input = f.getItem(0);
        var fuel = f.getItem(1);
        var output = f.getItem(2);
        Item consuming = input.isEmpty() ? null : input.getItem();
        MachineState st;
        if (lit > 0 && progress > 0) st = MachineState.WORKING;
        else if (input.isEmpty()) st = MachineState.IDLE;
        else if (!output.isEmpty() && output.getCount() >= output.getMaxStackSize()) st = MachineState.OUTPUT_FULL;
        else if (lit <= 0 && fuel.isEmpty()) st = MachineState.NO_FUEL;
        else st = MachineState.WORKING; // has input and fuel, about to advance
        if (st == MachineState.IDLE) return Reading.of(st, 0, 0, null);
        // which smelting recipe is it on? (vanilla recipe lookup for the item in its input slot)
        ResourceLocation rid = null;
        if (f.getLevel() != null) {
            RecipeType<? extends AbstractCookingRecipe> type = f instanceof BlastFurnaceBlockEntity ? RecipeType.BLASTING
                    : f instanceof SmokerBlockEntity ? RecipeType.SMOKING : RecipeType.SMELTING;
            rid = f.getLevel().getRecipeManager().getRecipeFor(type, new SingleRecipeInput(input), f.getLevel()).map(RecipeHolder::id).orElse(null);
        }
        return new Reading(st, progress, total, null, Set.of(), consuming, List.of(), rid);
    }

    /** AE2 molecular assembler: progress 0-100 %, powered, and the pattern it's working on. */
    private static Reading assembler(appeng.blockentity.crafting.MolecularAssemblerBlockEntity ma) {
        var acc = (dev.ae2lattice.mixin.MolecularAssemblerAccessor) ma;
        var plan = acc.lattice$getPlan();
        boolean gridEmpty = acc.lattice$getGrid().isEmpty();
        if (plan == null && gridEmpty) return Reading.of(MachineState.IDLE, 0, 0, null);
        if (!ma.isPowered()) {
            return new Reading(MachineState.WAITING, 0, 0, Component.translatable("gui.ae2lattice.machine.no_power"), Set.of(), null, List.of(), null);
        }
        Set<Item> making = new LinkedHashSet<>();
        var out = plan == null ? null : plan.getPrimaryOutput();
        if (out != null && out.what() instanceof appeng.api.stacks.AEItemKey ik) making.add(ik.getItem());
        // progress is a percentage for assemblers: encoded as maxProgress = -100 (see MachineInfo.isPercent)
        return new Reading(MachineState.WORKING, ma.getCraftingProgress(), -100, null, making, null, List.of(), null);
    }

    /** GregTech CEu: MetaMachineBlockEntity -> MetaMachine -> RecipeLogic. Reflection, so GT stays optional. */
    @Nullable
    private static Reading gregtech(BlockEntity be) {
        Object machine = GregTech.machine(be);
        if (machine == null) return null;
        if (GregTech.isController(machine) && !GregTech.formed(machine)) {
            return Reading.of(MachineState.UNKNOWN, 0, 0, null);
        }
        Object logic = Reflect.invoke(machine, "getRecipeLogic");
        if (logic == null) return null;
        Object status = Reflect.invoke(logic, "getStatus");
        int progress = Reflect.invoke(logic, "getProgress") instanceof Integer i ? i : 0;
        int max = Reflect.invoke(logic, "getMaxProgress") instanceof Integer i ? i : 0;
        Object failure = Reflect.invoke(logic, "getWaitingReason");
        if (failure == null) failure = Reflect.invoke(logic, "getBestFailureReason");
        Component reason = failure instanceof Component c ? c : null;
        if (reason == null && status instanceof Enum<?> waiting && waiting.name().equals("WAITING")
                && Reflect.invoke(logic, "getFancyTooltip") instanceof List<?> tooltip && tooltip.size() == 1
                && tooltip.get(0) instanceof Component component) {
            reason = component;
        }
        String s = status instanceof Enum<?> e ? e.name() : "";
        MachineState st = switch (s) {
            case "WORKING" -> MachineState.WORKING;
            case "WAITING" -> MachineState.WAITING;
            case "SUSPEND" -> MachineState.SUSPENDED;
            case "IDLE" -> MachineState.IDLE;
            default -> MachineState.UNKNOWN;
        };
        if (st == MachineState.IDLE) return Reading.of(st, 0, 0, null);
        // Which recipe is it running? (what Jade shows as "Recipe Outputs")
        Object recipe = Reflect.invoke(logic, "getLastRecipe");
        ResourceLocation rid = null;
        if (recipe instanceof RecipeHolder<?> holder) {
            rid = holder.id();
            recipe = holder.value();
        } else {
            Object origin = Reflect.invoke(logic, "getLastOriginRecipe");
            Object id = Reflect.field(origin != null ? origin : recipe, "id");
            if (id == null) id = Reflect.invoke(recipe, "getId");
            if (id instanceof ResourceLocation location) rid = location;
        }
        Set<Item> making = recipeOutputItems(recipe);
        if (st == MachineState.WORKING && making.isEmpty()) {
            // Without this we can't tell which step a shared machine is working on - log once per machine type.
            if (UNREADABLE.add(machine.getClass().getName())) {
                dev.ae2lattice.Lattice.LOG.info("Lattice: can't read the current recipe of {} (recipe={}) - "
                        + "steps sharing this machine may both show as working", machine.getClass().getSimpleName(),
                        recipe == null ? "null" : recipe.getClass().getSimpleName());
            }
        }
        return new Reading(st, progress, max, st == MachineState.WAITING ? reason : null, making, null,
                recipeGroups(recipe), rid);
    }

    /**
     * The running recipe's inputs and outputs with amounts (what Jade shows). GregTech consumes inputs when a
     * recipe starts, so during processing they're in no slot - this is where they are.
     */
    private static List<InvGroup> recipeGroups(@Nullable Object recipe) {
        if (recipe == null) return List.of();
        var in = contents(Reflect.field(recipe, "inputs"), "in", true);
        var out = contents(Reflect.field(recipe, "outputs"), "out", false);
        var res = new ArrayList<InvGroup>(2);
        if (!in.items().isEmpty() || !in.fluids().isEmpty()) res.add(in);
        if (!out.items().isEmpty() || !out.fluids().isEmpty()) res.add(out);
        return res;
    }

    private static InvGroup contents(@Nullable Object map, String kind, boolean skipNotConsumed) {
        var items = new ArrayList<ItemStack>();
        var fluids = new ArrayList<FluidStack>();
        var caps = new ArrayList<Integer>();
        if (map instanceof Map<?, ?> m) {
            for (var list : m.values()) {
                if (!(list instanceof Collection<?> cs)) continue;
                for (var content : cs) {
                    // GT marks non-consumed inputs (e.g. programmed circuits) with chance 0
                    if (skipNotConsumed && recipeContentMember(content, "chance") instanceof Integer ch && ch == 0) {
                        continue;
                    }
                    Object ingredient = recipeContentMember(content, "content");
                    if (items.size() < 9) {
                        var stacks = ingredientItems(ingredient);
                        if (stacks.length > 0) items.add(stacks[0].copy());
                    }
                    if (ingredient instanceof SizedFluidIngredient fluid && fluids.size() < 4) {
                        var stacks = fluid.getFluids();
                        if (stacks.length == 0) continue;
                        fluids.add(stacks[0].copy());
                        caps.add(0);
                    }
                }
            }
        }
        return new InvGroup(kind, items, 0, fluids, caps);
    }

    private static Set<Item> recipeOutputItems(@Nullable Object recipe) {
        var out = new LinkedHashSet<Item>();
        if (recipe == null) return out;
        if (!(Reflect.field(recipe, "outputs") instanceof Map<?, ?> outputs)) return out;
        for (var list : outputs.values()) {
            if (!(list instanceof Collection<?> contents)) continue;
            for (var content : contents) {
                for (var stack : ingredientItems(recipeContentMember(content, "content"))) {
                    if (!stack.isEmpty()) out.add(stack.getItem());
                }
            }
        }
        return out;
    }

    @Nullable
    private static Object recipeContentMember(Object content, String name) {
        var value = Reflect.invoke(content, name);
        return value != null ? value : Reflect.field(content, name);
    }

    private static ItemStack[] ingredientItems(@Nullable Object ingredient) {
        if (ingredient instanceof SizedIngredient sized) return sized.getItems();
        if (ingredient instanceof Ingredient plain) return plain.getItems();
        return new ItemStack[0];
    }

    private MachineProbe() {}
}
