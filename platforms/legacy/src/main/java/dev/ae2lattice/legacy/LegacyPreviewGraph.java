package dev.ae2lattice.legacy;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import appeng.api.storage.data.IAEItemStack;
import dev.ae2lattice.client.TreeLayout;
import dev.ae2lattice.server.LegacyJobSnapshot;

final class LegacyPreviewGraph {
    private static final int NODE_WIDTH = 100;
    private static final int NODE_HEIGHT = 19;
    private final List<Node> nodes = new ArrayList<>();
    private final List<Edge> edges = new ArrayList<>();

    interface Painter {
        void fill(int x, int y, int right, int bottom, int color);
        void label(String text, int x, int y, int width, int color);
    }

    static LegacyPreviewGraph from(LegacyJobSnapshot job, Function<IAEItemStack, String> name) {
        LegacyPreviewGraph graph = new LegacyPreviewGraph();
        Map<IAEItemStack, Node> producers = new HashMap<>();
        Map<IAEItemStack, Node> ingredients = new HashMap<>();
        Map<LegacyJobSnapshot.Step, Node> steps = new HashMap<>();

        for (LegacyJobSnapshot.Step step : job.steps) {
            if (step.outputs.isEmpty()) continue;
            IAEItemStack key = step.outputs.get(0).key();
            Node node = graph.add(name.apply(key), 0xFF394F63);
            producers.putIfAbsent(key, node);
            steps.put(step, node);
        }
        for (LegacyJobSnapshot.Step step : job.steps) {
            Node node = steps.get(step);
            if (node != null) {
                for (LegacyJobSnapshot.Output output : step.outputs) producers.putIfAbsent(output.key(), node);
            }
        }
        for (LegacyJobSnapshot.Step step : job.steps) {
            Node consumer = steps.get(step);
            if (consumer == null) continue;
            Set<Node> linked = new HashSet<>();
            for (IAEItemStack input : step.inputs()) {
                Node source = producers.get(input);
                if (source == null || source == consumer) {
                    source = ingredients.computeIfAbsent(input, key -> graph.add(name.apply(key), 0xFF353941));
                }
                if (linked.add(source)) graph.edges.add(new Edge(source, consumer));
            }
        }
        IAEItemStack target = job.finalOutput();
        Node root = target == null ? null : producers.get(target);
        if (root == null && target != null) root = graph.add(name.apply(target), 0xFF394F63);
        TreeLayout.place(graph.nodes, root, graph.edges, edge -> edge.from, edge -> edge.to, 133, node -> 24,
                (node, x, y) -> {
                    node.x = x;
                    node.y = y;
                });
        return graph;
    }

    int draw(Painter painter, int left, int top, int right, int bottom) {
        if (nodes.isEmpty() || right <= left || bottom <= top) return top;
        float minY = Float.MAX_VALUE;
        float maxY = -Float.MAX_VALUE;
        float maxX = 0;
        for (Node node : nodes) {
            minY = Math.min(minY, node.y);
            maxY = Math.max(maxY, node.y + NODE_HEIGHT);
            maxX = Math.max(maxX, node.x + NODE_WIDTH);
        }
        float scaleX = Math.min(1, (right - left) / maxX);
        float scaleY = Math.min(1, (bottom - top) / (maxY - minY));
        int width = Math.round(NODE_WIDTH * scaleX);
        int height = Math.round(NODE_HEIGHT * scaleY);
        if (width < 2 || height < 2) return top;
        for (Edge edge : edges) {
            int source = left + Math.round(edge.from.x * scaleX) + width;
            int target = left + Math.round(edge.to.x * scaleX);
            int sourceY = top + Math.round((edge.from.y - minY) * scaleY) + height / 2;
            int targetY = top + Math.round((edge.to.y - minY) * scaleY) + height / 2;
            if (source >= target) continue;
            int middle = (source + target) / 2;
            painter.fill(source, sourceY, middle + 1, sourceY + 1, 0xFF8294A5);
            painter.fill(middle, Math.min(sourceY, targetY), middle + 1, Math.max(sourceY, targetY) + 1, 0xFF8294A5);
            painter.fill(middle, targetY, target, targetY + 1, 0xFF8294A5);
        }
        for (Node node : nodes) {
            int x = left + Math.round(node.x * scaleX);
            int y = top + Math.round((node.y - minY) * scaleY);
            painter.fill(x, y, x + width, y + height, node.color);
            if (height >= 10 && width >= 12) painter.label(node.label, x + 2, y + (height - 8) / 2, width - 4, 0xFFFFFFFF);
        }
        return top + Math.round((maxY - minY) * scaleY) + 5;
    }

    private Node add(String label, int color) {
        Node node = new Node(label, color);
        nodes.add(node);
        return node;
    }

    private static final class Node {
        final String label;
        final int color;
        float x;
        float y;

        Node(String label, int color) {
            this.label = label;
            this.color = color;
        }
    }

    private static final class Edge {
        final Node from;
        final Node to;

        Edge(Node from, Node to) {
            this.from = from;
            this.to = to;
        }
    }
}
