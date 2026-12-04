package dev.ae2lattice.server;

import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.crafting.FluidIngredient;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;
import org.jetbrains.annotations.Nullable;

/** Converts the verified GregTech ranged wrappers without rolling or changing their sample. */
final class GregTechIngredient {
    private static final String PACKAGE = "com.gregtechceu.gtceu.api.recipe.ingredient.";

    @Nullable
    static Object read(@Nullable Object value) {
        Object inner = switch (value) {
            case SizedIngredient item -> item.ingredient().getCustomIngredient();
            case Ingredient item -> item.getCustomIngredient();
            case SizedFluidIngredient fluid -> fluid.ingredient();
            case null, default -> value;
        };
        if (inner == null) return value;
        return switch (inner.getClass().getName()) {
            case PACKAGE + "IntProviderIngredient" -> {
                var amount = amount(inner);
                yield amount > 0 && Reflect.invoke(inner, "getInner") instanceof Ingredient item
                        ? new SizedIngredient(item, amount) : null;
            }
            case PACKAGE + "IntProviderFluidIngredient" -> {
                var amount = amount(inner);
                yield amount > 0 && Reflect.invoke(inner, "getInner") instanceof FluidIngredient fluid
                        ? new SizedFluidIngredient(fluid, amount) : null;
            }
            default -> value;
        };
    }

    private static int amount(Object ranged) {
        if (Reflect.invoke(ranged, "getSampledCount") instanceof Integer sampled && sampled >= 0) {
            return sampled;
        }
        if (Reflect.invoke(ranged, "getCountProvider") instanceof IntProvider provider
                && provider.getMinValue() == provider.getMaxValue()) {
            return provider.getMinValue();
        }
        return 0;
    }

    private GregTechIngredient() {}
}
