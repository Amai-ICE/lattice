package dev.ae2lattice.client;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

class TreeLayoutTest {
    @Test
    void placesIngredientsBeforeTheirConsumerAndSeparatesMachineRows() {
        var edges = List.of(new Edge("ore", "ingot"), new Edge("fuel", "ingot"));
        Map<String, Position> result = new HashMap<>();
        TreeLayout.place(List.of("ingot", "ore", "fuel"), "ingot", edges, Edge::from, Edge::to,
                133, node -> node.equals("ore") ? 40 : 24,
                (node, x, y) -> result.put(node, new Position(x, y)));
        assertEquals(new Position(133, 0), result.get("ingot"));
        assertEquals(new Position(0, -20), result.get("ore"));
        assertEquals(new Position(0, 20), result.get("fuel"));
    }

    @Test
    void preservesStablePositionsForAnIsolatedNodeAndACycle() {
        var edges = List.of(new Edge("a", "b"), new Edge("b", "a"));
        Map<String, Position> result = new HashMap<>();
        TreeLayout.place(List.of("a", "b", "isolated"), "a", edges, Edge::from, Edge::to,
                133, node -> 24, (node, x, y) -> result.put(node, new Position(x, y)));
        assertEquals(new Position(0, 0), result.get("a"));
        assertEquals(new Position(133, 0), result.get("b"));
        assertEquals(new Position(399, 0), result.get("isolated"));
    }

    private record Edge(String from, String to) {}
    private record Position(float x, float y) {}
}
