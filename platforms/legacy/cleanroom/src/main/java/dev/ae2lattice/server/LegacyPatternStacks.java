package dev.ae2lattice.server;

import java.util.Arrays;
import java.util.List;

import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.api.storage.data.IAEItemStack;

final class LegacyPatternStacks {
    static List<IAEItemStack> inputs(ICraftingPatternDetails pattern) {
        return Arrays.asList(pattern.getCondensedInputs());
    }

    static List<IAEItemStack> outputs(ICraftingPatternDetails pattern) {
        return Arrays.asList(pattern.getCondensedOutputs());
    }

    private LegacyPatternStacks() {}
}
