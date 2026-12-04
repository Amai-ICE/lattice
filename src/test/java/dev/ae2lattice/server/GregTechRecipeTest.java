package dev.ae2lattice.server;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;

import dev.ae2lattice.net.SnapshotData.MachineState;
import org.junit.jupiter.api.Test;

class GregTechRecipeTest {
    @Test
    void acceptsAnIngredientAlternativeAndAnOptionalCircuit() {
        var iron = "iron";
        var copper = "copper";
        var circuit = "circuit";
        var requirements = List.of(
                new GregTechRecipe.IngredientAmount<String>(key -> key.equals(iron) || key.equals(copper), 2, true),
                new GregTechRecipe.IngredientAmount<String>(circuit::equals, 1, false));

        assertTrue(GregTechRecipe.fitsInputs(requirements, Map.of(copper, 2L)));
        assertTrue(GregTechRecipe.fitsInputs(requirements, Map.of(copper, 2L, circuit, 1L)));
        assertFalse(GregTechRecipe.fitsInputs(requirements, Map.of(copper, 1L)));
    }

    @Test
    void aSingleAcceptedStackCannotFillTwoRequirementsTwice() {
        var iron = "iron";
        var copper = "copper";
        var requirements = List.of(
                new GregTechRecipe.IngredientAmount<String>(key -> key.equals(iron) || key.equals(copper), 2, true),
                new GregTechRecipe.IngredientAmount<String>(iron::equals, 2, true));

        assertFalse(GregTechRecipe.fitsInputs(requirements, Map.of(iron, 2L)));
        assertTrue(GregTechRecipe.fitsInputs(requirements, Map.of(iron, 2L, copper, 2L)));
    }

    @Test
    void oneProductSlotCannotSupplyTwoAlternativeOutputs() {
        var products = List.of(
                new GregTechRecipe.IngredientAmount<String>(key -> key.equals("iron") || key.equals("copper"), 1, true),
                new GregTechRecipe.IngredientAmount<String>("slag"::equals, 2, true));

        assertTrue(GregTechRecipe.fitsOutputs(products, Map.of("iron", 1L)));
        assertFalse(GregTechRecipe.fitsOutputs(products, Map.of("iron", 1L, "copper", 1L)));
    }

    @Test
    void pausedDestinationsCanStillAccountForExecution() {
        assertFalse(MachineState.IDLE.canAccountForExecution());
        assertTrue(MachineState.WAITING.canAccountForExecution());
        assertTrue(MachineState.SUSPENDED.canAccountForExecution());
        assertTrue(MachineState.UNKNOWN.canAccountForExecution());
    }
}
