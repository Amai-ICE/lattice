package dev.ae2lattice.server;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ReflectTest {
    public record RecordContent(String content, int chance) {}

    public static final class LegacyContent {
        public final String content = "ingredient";
        public final int chance = 0;
    }

    @Test
    void readsRecipeContentFromAccessorsAndLegacyFields() {
        for (var entry : new Object[] {new RecordContent("ingredient", 0), new LegacyContent()}) {
            assertEquals("ingredient", Reflect.member(entry, "content"));
            assertEquals(0, Reflect.member(entry, "chance"));
        }
    }
}
