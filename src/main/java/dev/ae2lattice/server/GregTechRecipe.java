package dev.ae2lattice.server;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

import appeng.api.crafting.IPatternDetails;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import net.minecraft.world.item.crafting.Ingredient;
//? if >=1.21 {
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;
//?}
import org.jetbrains.annotations.Nullable;

/** Read-only comparison of an accepted AE2 push with a GregTech recipe. */
record GregTechRecipe(@Nullable Definition original, @Nullable Definition execution) {
    enum Match { COMPATIBLE, MISMATCH, UNKNOWN }

    record IngredientAmount<K>(Predicate<K> accepts, int amount, boolean consumed) {}
    record Contents(List<IngredientAmount<AEKey>> entries, boolean complete) {}
    record Definition(Contents inputs, Contents outputs) {}

    static GregTechRecipe read(@Nullable Object original, @Nullable Object execution) {
        return new GregTechRecipe(definition(original), definition(execution));
    }

    @Nullable
    private static Definition definition(@Nullable Object recipe) {
        return recipe == null ? null : new Definition(contents(recipe, "inputs"), contents(recipe, "outputs"));
    }

    Match compare(IPatternDetails pattern, Map<AEKey, Long> accepted) {
        var outputs = new HashMap<AEKey, Long>();
        for (var output : pattern.getOutputs()) {
            if (output != null && output.amount() > 0) outputs.merge(output.what(), output.amount(), Long::sum);
        }
        if (outputs.isEmpty() || execution == null) return Match.UNKNOWN;
        if (execution.outputs.complete && (original == null || original.outputs.complete)) {
            for (var key : outputs.keySet()) {
                if (!has(execution.outputs, key) && (original == null || !has(original.outputs, key))) {
                    return Match.MISMATCH;
                }
            }
        }

        // Prefer base-recipe quantities. Runtime multipliers and arbitrary recipe modifications are not reversible.
        var base = original != null ? original : execution;
        if (!base.inputs.complete || !execution.outputs.complete || !base.outputs.complete
                || !fitsOutputs(base.outputs.entries, outputs) || !fitsOutputs(execution.outputs.entries, outputs)) {
            return Match.UNKNOWN;
        }
        if (accepted.isEmpty()) {
            // Only use encoded inputs that specify a single choice. A representative choice is not evidence.
            var encoded = new HashMap<AEKey, Long>();
            for (var input : pattern.getInputs()) {
                var choices = input.getPossibleInputs();
                if (choices.length != 1) return Match.UNKNOWN;
                encoded.merge(choices[0].what(), choices[0].amount() * input.getMultiplier(), Long::sum);
            }
            accepted = encoded;
        }
        return fitsInputs(base.inputs.entries, accepted) ? Match.COMPATIBLE : Match.UNKNOWN;
    }

    static <K> boolean fitsInputs(List<IngredientAmount<K>> requirements, Map<K, Long> accepted) {
        var remaining = new HashMap<>(accepted);
        // Try constrained ingredients first. A failed allocation is inconclusive for overlapping alternatives.
        var consumed = requirements.stream().filter(IngredientAmount::consumed)
                .sorted(java.util.Comparator.comparingLong(ingredient ->
                        accepted.keySet().stream().filter(ingredient.accepts).count())).toList();
        for (var requirement : consumed) {
            long needed = requirement.amount;
            for (var entry : remaining.entrySet()) {
                if (!requirement.accepts.test(entry.getKey())) continue;
                long used = Math.min(needed, entry.getValue());
                entry.setValue(entry.getValue() - used);
                needed -= used;
                if (needed == 0) break;
            }
            if (needed > 0) return false;
        }
        for (var left : remaining.entrySet()) {
            if (left.getValue() > 0 && requirements.stream().noneMatch(ingredient ->
                    !ingredient.consumed && ingredient.accepts.test(left.getKey()))) return false;
        }
        return true;
    }

    static <K> boolean fitsOutputs(List<IngredientAmount<K>> products, Map<K, Long> expected) {
        var available = new long[products.size()];
        for (int index = 0; index < available.length; index++) available[index] = products.get(index).amount;
        var demands = expected.entrySet().stream().sorted(java.util.Comparator.comparingLong(demand ->
                products.stream().filter(product -> product.accepts.test(demand.getKey())).count())).toList();
        for (var demand : demands) {
            long needed = demand.getValue();
            for (int index = 0; index < available.length; index++) {
                if (!products.get(index).accepts.test(demand.getKey())) continue;
                long used = Math.min(needed, available[index]);
                available[index] -= used;
                needed -= used;
                if (needed == 0) break;
            }
            if (needed > 0) return false;
        }
        return true;
    }

    private static boolean has(Contents contents, AEKey key) {
        return contents.entries.stream().anyMatch(ingredient -> ingredient.accepts.test(key));
    }

    private static Contents contents(Object recipe, String member) {
        var entries = new ArrayList<IngredientAmount<AEKey>>();
        if (!(Reflect.field(recipe, member) instanceof Map<?, ?> map)) return new Contents(entries, false);
        boolean complete = true;
        for (var value : map.values()) {
            if (!(value instanceof List<?> list)) {
                complete = false;
                continue;
            }
            for (var entry : list) {
                var amount = ingredient(entry, member.equals("inputs"));
                if (amount == null) complete = false;
                else entries.add(amount);
            }
        }
        return new Contents(entries, complete);
    }

    @Nullable
    private static IngredientAmount<AEKey> ingredient(Object entry, boolean input) {
        //? if >=1.21 {
        var content = GregTechIngredient.read(Reflect.member(entry, "content"));
        var chance = Reflect.member(entry, "chance");
        if (!(chance instanceof Integer probability)) return null;
        boolean consumed = !input || probability != 0;
        return switch (content) {
            case SizedIngredient item -> new IngredientAmount<>(
                    key -> key instanceof AEItemKey stack && item.ingredient().test(stack.toStack()), item.count(),
                    consumed);
            case Ingredient item -> new IngredientAmount<>(
                    key -> key instanceof AEItemKey stack && item.test(stack.toStack()), 1, consumed);
            case SizedFluidIngredient fluid -> new IngredientAmount<>(
                    key -> key instanceof AEFluidKey stack && fluid.ingredient().test(stack.toStack(1)), fluid.amount(),
                    consumed);
            case null, default -> null;
        };
        //?} else {
        /*
        return null;
        *///?}
    }
}
