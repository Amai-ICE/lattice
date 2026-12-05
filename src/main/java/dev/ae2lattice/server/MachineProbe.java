package dev.ae2lattice.server;

import dev.ae2lattice.TextComponents;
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
//? if >=1.21 {
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SingleRecipeInput;
//?}
import net.minecraft.world.item.crafting.RecipeType;
//? if <1.21 {
/*
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.crafting.Recipe;
*///?}
import net.minecraft.world.level.block.entity.BlastFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.SmokerBlockEntity;
//? if >=1.21 {
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;
//?} else {
/*
import net.minecraftforge.fluids.FluidStack;
*///?}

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
            Set<Item> making, @Nullable Item consuming, List<InvGroup> recipe, @Nullable ResourceLocation recipeId,
            @Nullable GregTechRecipe gregTechRecipe) {
        Reading(MachineState state, int progress, int maxProgress, @Nullable Component reason,
                Set<Item> making, @Nullable Item consuming, List<InvGroup> recipe, @Nullable ResourceLocation recipeId) {
            this(state, progress, maxProgress, reason, making, consuming, recipe, recipeId, null);
        }
        static final Reading UNLOADED = new Reading(MachineState.UNLOADED, 0, 0, null, Set.of(), null, List.of(), null);
        static final Reading UNKNOWN = new Reading(MachineState.UNKNOWN, 0, 0, null, Set.of(), null, List.of(), null);

        static Reading of(MachineState s, int progress, int max, @Nullable Component reason) {
            return new Reading(s, progress, max, reason, Set.of(), null, List.of(), null);
        }
    }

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
            //? if >=1.21 {
            rid = f.getLevel().getRecipeManager().getRecipeFor(type, new SingleRecipeInput(input), f.getLevel()).map(RecipeHolder::id).orElse(null);
            //?} else {
            /*
            rid = f.getLevel().getRecipeManager().getRecipeFor(type, new SimpleContainer(input), f.getLevel()).map(Recipe::getId).orElse(null);
            *///?}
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
            return new Reading(MachineState.WAITING, 0, 0, TextComponents.translatable("gui.ae2lattice.machine.no_power"), Set.of(), null, List.of(), null);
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
            return gregTechState(MachineState.UNKNOWN);
        }
        Object logic = Reflect.invoke(machine, "getRecipeLogic");
        if (logic == null) return gregTechState(MachineState.UNKNOWN);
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
        if (st == MachineState.IDLE || st == MachineState.UNKNOWN || (st == MachineState.SUSPENDED && max <= 0)) {
            return gregTechState(st);
        }
        //? if >=1.21 {
        Object rolled = Reflect.invoke(logic, "getLastRecipe");
        Object unrolled = Reflect.invoke(logic, "getLastUnrolledRecipe");
        Object execution = unrolled != null ? unrolled : rolled;
        Object origin = Reflect.invoke(logic, "getLastOriginRecipe");
        var id = recipeId(origin);
        if (id == null) id = recipeId(execution);
        if (id == null) id = recipeId(rolled);

        Object active = recipeValue(execution);
        Object sampled = recipeValue(rolled);
        return new Reading(st, progress, max, st == MachineState.WAITING ? reason : null,
                recipeOutputItems(sampled != null ? sampled : active), null, recipeGroups(active, sampled), id,
                GregTechRecipe.read(recipeValue(origin), active));
        //?} else {
        /*
        var id = recipeId(Reflect.invoke(logic, "getLastOriginRecipe"));
        return new Reading(st, progress, max, st == MachineState.WAITING ? reason : null,
                Set.of(), null, List.of(), id, GregTechRecipe.read(null, null));
        *///?}
    }

    //? if >=1.21 {
    @Nullable
    private static Object recipeValue(@Nullable Object recipe) {
        return recipe instanceof RecipeHolder<?> holder ? holder.value() : recipe;
    }
    //?}

    @Nullable
    private static ResourceLocation recipeId(@Nullable Object recipe) {
        //? if >=1.21 {
        if (recipe instanceof RecipeHolder<?> holder) return holder.id();
        //?}
        Object id = Reflect.field(recipe, "id");
        if (id == null) id = Reflect.invoke(recipe, "getId");
        return id instanceof ResourceLocation location ? location : null;
    }

    private static Reading gregTechState(MachineState state) {
        return new Reading(state, 0, 0, null, Set.of(), null, List.of(), null, GregTechRecipe.read(null, null));
    }

    //? if >=1.21 {
    /**
     * The running recipe's inputs and outputs with amounts (what Jade shows). GregTech consumes inputs when a
     * recipe starts, so during processing they're in no slot - this is where they are.
     */
    private static List<InvGroup> recipeGroups(@Nullable Object recipe, @Nullable Object sampled) {
        if (recipe == null) return List.of();
        var in = recipeGroup(recipe, sampled, "inputs", "in", true);
        var out = recipeGroup(recipe, sampled, "outputs", "out", false);
        var res = new ArrayList<InvGroup>(2);
        if (!in.items().isEmpty() || !in.fluids().isEmpty()) res.add(in);
        if (!out.items().isEmpty() || !out.fluids().isEmpty()) res.add(out);
        return res;
    }

    private static InvGroup recipeGroup(Object recipe, @Nullable Object sampled, String member, String kind,
            boolean skipNotConsumed) {
        var unrolled = contents(Reflect.field(recipe, member), kind, skipNotConsumed);
        if (sampled == null || sampled == recipe) return unrolled;
        var rolled = contents(Reflect.field(sampled, member), kind, skipNotConsumed);
        // The rolled recipe reports actual amounts for ranges that are still undecided in the unrolled view.
        return rolled.items().size() + rolled.fluids().size() > unrolled.items().size() + unrolled.fluids().size()
                ? rolled : unrolled;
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
                    if (skipNotConsumed && Reflect.member(content, "chance") instanceof Integer ch && ch == 0) {
                        continue;
                    }
                    Object ingredient = GregTechIngredient.read(Reflect.member(content, "content"));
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
                for (var stack : ingredientItems(GregTechIngredient.read(Reflect.member(content, "content")))) {
                    if (!stack.isEmpty()) out.add(stack.getItem());
                }
            }
        }
        return out;
    }

    private static ItemStack[] ingredientItems(@Nullable Object ingredient) {
        if (ingredient instanceof SizedIngredient sized) return sized.getItems();
        if (ingredient instanceof Ingredient plain) return plain.getItems();
        return new ItemStack[0];
    }

    //?}
    private MachineProbe() {}
}
