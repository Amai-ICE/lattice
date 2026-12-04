package dev.ae2lattice.server;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

final class GregTech {
    private static final String API = "com.gregtechceu.gtceu.api.machine.";
    private static final String PART = API + "feature.multiblock.IMultiPart";
    private static final String CONTROLLER = API + "feature.multiblock.IMultiController";
    private static final String PART_CLASS = API + "multiblock.part.MultiblockPartMachine";
    private static final String CONTROLLER_CLASS = API + "multiblock.MultiblockControllerMachine";
    private static final Set<String> DIAGNOSTICS = ConcurrentHashMap.newKeySet();

    @Nullable
    static Object machine(@Nullable BlockEntity entity) {
        if (entity == null || entity.isRemoved()) return null;
        // Newer GregTech versions store MetaMachine itself as the block entity.
        var wrapped = Reflect.invoke(entity, "getMetaMachine");
        return wrapped != null ? wrapped : implementsType(entity, API + "MetaMachine") ? entity : null;
    }

    static boolean isPart(@Nullable Object machine) {
        return implementsType(machine, PART_CLASS) || implementsType(machine, PART);
    }

    static boolean isController(@Nullable Object machine) {
        return implementsType(machine, CONTROLLER_CLASS) || implementsType(machine, CONTROLLER);
    }

    private static boolean implementsType(@Nullable Object machine, String name) {
        return machine != null && implementsType(machine.getClass(), name);
    }

    private static boolean implementsType(@Nullable Class<?> type, String name) {
        if (type == null) return false;
        if (type.getName().equals(name)) return true;
        for (var iface : type.getInterfaces()) {
            if (implementsType(iface, name)) return true;
        }
        return implementsType(type.getSuperclass(), name);
    }

    static boolean formed(Object controller) {
        return Boolean.TRUE.equals(Reflect.invoke(controller, "isFormed"));
    }

    static List<BlockPos> parts(Object controller) {
        var value = Reflect.declaredField(controller, CONTROLLER_CLASS, "partPositions", BlockPos[].class);
        if (value instanceof BlockPos[] positions) {
            var result = new ArrayList<BlockPos>(positions.length);
            for (var pos : positions) {
                if (pos == null) return unsupported(controller, "partPositions");
                result.add(pos);
            }
            return result;
        }
        return unsupported(controller, "partPositions");
    }

    static boolean hasControllerPosition(Object part, BlockPos pos) {
        var value = Reflect.declaredField(part, PART_CLASS, "controllerPositions", Set.class);
        return value instanceof Set<?> positions && positions.contains(pos);
    }

    static boolean hasUnloadedController(Level level, Object part) {
        var value = Reflect.declaredField(part, PART_CLASS, "controllerPositions", Set.class);
        if (!(value instanceof Set<?> positions)) return true;
        for (var entry : positions) {
            if (!(entry instanceof BlockPos pos) || !level.isLoaded(pos)) return true;
        }
        return false;
    }

    // GregTech association getters may rebuild their caches through unchecked world lookups.
    static List<BlockPos> controllers(Level level, BlockPos endpoint, Object part) {
        var value = Reflect.declaredField(part, PART_CLASS, "controllerPositions", Set.class);
        if (!(value instanceof Set<?> positions)) return unsupported(part, "controllerPositions");
        var result = new ArrayList<BlockPos>();
        for (var entry : positions) {
            if (!(entry instanceof BlockPos pos)) return unsupported(part, "controllerPositions");
            if (!level.isLoaded(pos)) continue;
            var controller = machine(level.getBlockEntity(pos));
            if (isController(controller) && formed(controller) && parts(controller).contains(endpoint)) {
                result.add(pos.immutable());
            }
        }
        result.sort(BlockPos::compareTo);
        return result;
    }

    private static List<BlockPos> unsupported(Object machine, String field) {
        var type = machine.getClass().getName();
        if (DIAGNOSTICS.add(type + "#" + field)) {
            dev.ae2lattice.Lattice.LOG.warn("Lattice could not read GregTech association {} on {}", field, type);
        }
        return List.of();
    }

    private GregTech() {}
}
