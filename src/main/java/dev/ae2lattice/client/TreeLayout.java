package dev.ae2lattice.client;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.ToIntFunction;

/** Places crafting steps in columns with their ingredients to the left. */
public final class TreeLayout {
    @FunctionalInterface
    public interface Placement<N> {
        void place(N node, float x, float y);
    }

    public static <N, E> void place(List<N> nodes, N root, List<E> edges,
            Function<E, N> source, Function<E, N> consumer,
            int columnWidth, ToIntFunction<N> rowHeight, Placement<N> placement) {
        Map<N, Integer> ranks = new IdentityHashMap<>();
        Map<N, List<N>> outgoing = new IdentityHashMap<>();
        for (N node : nodes) {
            ranks.put(node, -1);
            outgoing.put(node, new ArrayList<>());
        }
        for (E edge : edges) outgoing.get(source.apply(edge)).add(consumer.apply(edge));
        if (root != null) ranks.put(root, 0);
        int cap = nodes.size() + 1;
        relax(edges, source, consumer, ranks, cap);
        for (N node : nodes) {
            if (ranks.get(node) < 0 && outgoing.get(node).stream().noneMatch(target -> ranks.get(target) >= 0)) {
                ranks.put(node, 1);
            }
        }
        relax(edges, source, consumer, ranks, cap);
        Map<Integer, List<N>> columns = new HashMap<>();
        int maxRank = 0;
        for (N node : nodes) {
            int rank = ranks.get(node);
            if (rank < 0) rank = 1;
            columns.computeIfAbsent(rank, ignored -> new ArrayList<>()).add(node);
            maxRank = Math.max(maxRank, rank);
        }

        Map<N, Float> placedY = new IdentityHashMap<>();
        for (int rank = 0; rank <= maxRank; rank++) {
            List<N> column = columns.getOrDefault(rank, Collections.emptyList());
            if (column.isEmpty()) continue;
            List<N> ordered = new ArrayList<>(column);
            Map<N, Float> desiredY = new IdentityHashMap<>();
            for (N node : column) {
                float sum = 0;
                int count = 0;
                for (N target : outgoing.get(node)) {
                    Float y = placedY.get(target);
                    if (y != null) {
                        sum += y;
                        count++;
                    }
                }
                desiredY.put(node, count == 0 ? 0 : sum / count);
            }
            ordered.sort(Comparator.comparingDouble(desiredY::get));
            float nextFree = Float.NEGATIVE_INFINITY;
            float[] positions = new float[ordered.size()];
            float shift = 0;
            for (int i = 0; i < ordered.size(); i++) {
                N node = ordered.get(i);
                float desired = desiredY.get(node);
                positions[i] = Math.max(desired, nextFree);
                nextFree = positions[i] + rowHeight.applyAsInt(node);
                shift += desired - positions[i];
            }
            shift /= ordered.size();
            for (int i = 0; i < ordered.size(); i++) {
                N node = ordered.get(i);
                float y = positions[i] + shift;
                placement.place(node, (maxRank - rank) * columnWidth, y);
                placedY.put(node, y);
            }
        }
    }

    private static <N, E> void relax(List<E> edges, Function<E, N> source, Function<E, N> consumer,
            Map<N, Integer> ranks, int cap) {
        boolean changed = true;
        for (int pass = 0; changed && pass < cap; pass++) {
            changed = false;
            for (E edge : edges) {
                N node = source.apply(edge);
                int targetRank = ranks.get(consumer.apply(edge));
                if (targetRank >= 0 && targetRank < cap && ranks.get(node) <= targetRank) {
                    ranks.put(node, targetRank + 1);
                    changed = true;
                }
            }
        }
    }

    private TreeLayout() {}
}
