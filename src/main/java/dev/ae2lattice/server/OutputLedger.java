package dev.ae2lattice.server;

import java.util.ArrayDeque;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import org.jetbrains.annotations.Nullable;

/** Allocates a single job's receipts to observed pushes in push order for each output key. */
final class OutputLedger<K, S> {
    @FunctionalInterface
    interface Allocation<S> {
        void record(@Nullable S step, long retired, long received);
    }

    private static final class Claim<S> {
        final S step;
        long outstanding;

        Claim(S step, long outstanding) {
            this.step = step;
            this.outstanding = outstanding;
        }
    }

    private final Map<K, ArrayDeque<Claim<S>>> claims = new HashMap<>();
    private final Map<K, Long> unobserved = new HashMap<>();
    private final Map<K, Long> received = new HashMap<>();
    private final Map<S, Map<K, Long>> stepOutstanding = new HashMap<>();
    private final Map<S, Map<K, Long>> stepReceived = new HashMap<>();

    void restoreOutstanding(K key, long amount) {
        if (amount > 0) unobserved.put(key, amount);
    }

    void expect(S step, K key, long amount) {
        if (amount <= 0) return;
        ArrayDeque<Claim<S>> queue = claims.computeIfAbsent(key, ignored -> new ArrayDeque<>());
        Claim<S> tail = queue.peekLast();
        if (tail != null && tail.step.equals(step)) {
            tail.outstanding += amount;
        } else {
            queue.addLast(new Claim<>(step, amount));
        }
        stepOutstanding.computeIfAbsent(step, ignored -> new HashMap<>()).merge(key, amount, Long::sum);
    }

    void settle(K key, long retired, long accepted, Allocation<S> allocation) {
        if (retired <= 0) return;
        long credit = Math.max(0, Math.min(retired, accepted));
        if (credit > 0) received.merge(key, credit, Long::sum);

        // Waiting entries already present when observation began precede later pushes.
        long unknown = Math.min(retired, unobserved.getOrDefault(key, 0L));
        if (unknown > 0) {
            subtract(unobserved, key, unknown);
            long take = Math.min(credit, unknown);
            if (take > 0) allocation.record(null, unknown, take);
            retired -= unknown;
            credit -= take;
        }

        ArrayDeque<Claim<S>> queue = claims.get(key);
        while (retired > 0 && queue != null && !queue.isEmpty()) {
            Claim<S> head = queue.getFirst();
            long release = Math.min(retired, head.outstanding);
            // Allocate the accepted portion first, then retire the rejected remainder.
            long take = Math.min(credit, release);
            head.outstanding -= release;
            if (head.outstanding == 0) queue.removeFirst();
            subtract(stepOutstanding.get(head.step), key, release);
            if (take > 0) {
                stepReceived.computeIfAbsent(head.step, ignored -> new HashMap<>()).merge(key, take, Long::sum);
            }
            retired -= release;
            credit -= take;
            allocation.record(head.step, release, take);
        }
        if (queue != null && queue.isEmpty()) claims.remove(key);
        if (credit > 0) allocation.record(null, retired, credit);
    }

    long outstanding(S step, K key) {
        return stepOutstanding.getOrDefault(step, Collections.emptyMap()).getOrDefault(key, 0L);
    }

    boolean hasOutstanding(S step) {
        return !stepOutstanding.getOrDefault(step, Collections.emptyMap()).isEmpty();
    }

    long received(K key) {
        return received.getOrDefault(key, 0L);
    }

    long received(S step, K key) {
        return stepReceived.getOrDefault(step, Collections.emptyMap()).getOrDefault(key, 0L);
    }

    private void subtract(Map<K, Long> amounts, K key, long quantity) {
        amounts.computeIfPresent(key, (ignored, current) -> current == quantity ? null : current - quantity);
    }
}
