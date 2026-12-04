package dev.ae2lattice.server;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import org.jetbrains.annotations.Nullable;

/** Tiny cached reflection helper for optional mod integrations (GregTech). Never throws. */
final class Reflect {
    private static final Map<String, Optional<Method>> METHODS = new ConcurrentHashMap<>();

    @Nullable
    static Object invoke(@Nullable Object target, String name) {
        if (target == null) return null;
        var cls = target.getClass();
        var m = METHODS.computeIfAbsent(cls.getName() + "#" + name, k -> {
            try {
                return Optional.of(cls.getMethod(name));
            } catch (Throwable t) {
                return Optional.empty();
            }
        });
        if (m.isEmpty()) return null;
        try {
            return m.get().invoke(target);
        } catch (Throwable t) {
            return null;
        }
    }

    private static final Map<String, Optional<java.lang.reflect.Field>> FIELDS = new ConcurrentHashMap<>();

    @Nullable
    static Object field(@Nullable Object target, String name) {
        if (target == null) return null;
        var cls = target.getClass();
        var f = FIELDS.computeIfAbsent(cls.getName() + "." + name, k -> {
            try {
                return Optional.of(cls.getField(name));
            } catch (Throwable t) {
                return Optional.empty();
            }
        });
        if (f.isEmpty()) return null;
        try {
            return f.get().get(target);
        } catch (Throwable t) {
            return null;
        }
    }

    @Nullable
    static Object member(@Nullable Object target, String name) {
        var value = invoke(target, name);
        return value != null ? value : field(target, name);
    }

    private record DeclaredField(Class<?> type, String owner, String name, Class<?> fieldType) {}

    private static final Map<DeclaredField, Optional<java.lang.reflect.Field>> DECLARED_FIELDS =
            new ConcurrentHashMap<>();

    @Nullable
    static Object declaredField(Object target, String owner, String name, Class<?> fieldType) {
        var field = DECLARED_FIELDS.computeIfAbsent(new DeclaredField(target.getClass(), owner, name, fieldType), key -> {
            try {
                for (var type = key.type(); type != null; type = type.getSuperclass()) {
                    if (!type.getName().equals(key.owner())) continue;
                    var candidate = type.getDeclaredField(key.name());
                    if (candidate.getType() == key.fieldType() && candidate.trySetAccessible()) {
                        return Optional.of(candidate);
                    }
                    break;
                }
            } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
                // Optional integration with an incompatible implementation.
            }
            return Optional.empty();
        });
        try {
            return field.isPresent() ? field.get().get(target) : null;
        } catch (IllegalAccessException ignored) {
            return null;
        }
    }

    private Reflect() {}
}
