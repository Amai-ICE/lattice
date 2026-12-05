package dev.ae2lattice.server;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.jetbrains.annotations.Nullable;

import dev.ae2lattice.net.SnapshotData.InvGroup;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
//? if >=1.21 {
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
//?} else {
/*
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.items.IItemHandler;
*///?}

/**
 * Reads what's in a machine's slots and tanks. READ-ONLY: only getStackInSlot / getFluidInTank, never extract.
 */
final class InventoryReader {
    private static final int MAX_ITEMS = 9, MAX_FLUIDS = 4;

    private static final class Builder {
        final String kind;
        final List<ItemStack> items = new ArrayList<>();
        int empty;
        final List<FluidStack> fluids = new ArrayList<>();
        final List<Integer> caps = new ArrayList<>();

        Builder(String kind) {
            this.kind = kind;
        }

        void item(ItemStack s) {
            if (s.isEmpty()) empty++;
            else if (items.size() < MAX_ITEMS) items.add(s.copy());
        }

        void fluid(FluidStack f, int cap) {
            if (!f.isEmpty() && fluids.size() < MAX_FLUIDS) {
                fluids.add(f.copy());
                caps.add(cap);
            }
        }

        void items(IItemHandler h) {
            for (int i = 0; i < h.getSlots(); i++) item(h.getStackInSlot(i));
        }

        void fluids(IFluidHandler h) {
            for (int i = 0; i < h.getTanks(); i++) fluid(h.getFluidInTank(i), h.getTankCapacity(i));
        }

        boolean isEmpty() {
            return items.isEmpty() && fluids.isEmpty() && empty == 0;
        }

        InvGroup build() {
            return new InvGroup(kind, items, Math.min(empty, MAX_ITEMS), fluids, caps);
        }
    }

    static List<InvGroup> read(@Nullable MinecraftServer server, ResourceKey<Level> dim, BlockPos pos,
            List<MachineResolver.Target> endpoints) {
        if (server == null) return List.of();
        var level = server.getLevel(dim);
        if (level == null || !level.isLoaded(pos)) return List.of();
        BlockEntity be = level.getBlockEntity(pos);
        if (be == null) return List.of();
        try {
            if (be instanceof AbstractFurnaceBlockEntity f) {
                var in = new Builder("in");
                in.item(f.getItem(0));
                var fuel = new Builder("fuel");
                fuel.item(f.getItem(1));
                var out = new Builder("out");
                out.item(f.getItem(2));
                return List.of(in.build(), fuel.build(), out.build());
            }
            var gt = gregtech(be, endpoints);
            if (gt != null) return gt;
            return generic(be);
        } catch (Throwable t) {
            return List.of();
        }
    }

    /** GregTech: machine traits are tagged IN/OUT; for multiblocks, also look at the parts (buses/hatches). */
    @Nullable
    private static List<InvGroup> gregtech(BlockEntity be, List<MachineResolver.Target> endpoints) {
        Object machine = GregTech.machine(be);
        if (machine == null) return null;
        if (GregTech.isController(machine)) {
            return GregTech.formed(machine) ? multiblock(be.getLevel(), be.getBlockPos(), machine, endpoints) : List.of();
        }
        Map<String, Builder> groups = new LinkedHashMap<>();
        groups.put("in", new Builder("in"));
        groups.put("out", new Builder("out"));
        collectTraits(machine, groups);
        var out = new ArrayList<InvGroup>();
        for (var b : groups.values()) if (!b.isEmpty()) out.add(b.build());
        return out;
    }

    private static List<InvGroup> multiblock(Level level, BlockPos controllerPos, Object controller, List<MachineResolver.Target> endpoints) {
        var groups = new LinkedHashMap<String, Builder>();
        var items = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<IItemHandler, Boolean>());
        var fluids = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<IFluidHandler, Boolean>());
        boolean partial = false;
        for (var pos : new java.util.LinkedHashSet<>(GregTech.parts(controller))) {
            if (!level.isLoaded(pos)) {
                partial = true;
                continue;
            }
            var part = GregTech.machine(level.getBlockEntity(pos));
            if (!GregTech.isPart(part) || !GregTech.hasControllerPosition(part, controllerPos)) {
                partial = true;
                continue;
            }
            if (!(Reflect.invoke(part, "getTraits") instanceof Collection<?> traits)) {
                partial = true;
                continue;
            }
            for (var trait : traits) {
                String kind = direction(trait);
                if (kind == null) continue;
                var group = groups.computeIfAbsent(kind, Builder::new);
                if (trait instanceof IItemHandler) {
                    if (Reflect.field(trait, "storage") instanceof IItemHandler storage) {
                        if (items.add(storage)) group.items(storage);
                    } else {
                        partial = true;
                    }
                }
                if (trait instanceof IFluidHandler) {
                    if (Reflect.invoke(trait, "getStorages") instanceof IFluidHandler[] tanks) {
                        for (var tank : tanks) if (tank != null && fluids.add(tank)) group.fluids(tank);
                    } else {
                        partial = true;
                    }
                }
            }
        }
        // Use one endpoint when backing storage was unavailable. Multiple capability wrappers can alias.
        var fallback = new Builder("available_slots");
        if (items.isEmpty() || fluids.isEmpty()) {
            for (var endpoint : endpoints) {
                var pos = endpoint.endpoint().pos();
                if (pos.equals(controllerPos) || !level.isLoaded(pos)
                        || !endpoint.endpoint().dim().equals(level.dimension())) continue;
                //? if <1.21 {
                /*
                var endpointEntity = level.getBlockEntity(pos);
                if (endpointEntity == null) continue;
                *///?}
                if (items.isEmpty()) {
                    //? if >=1.21 {
                    var handler = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, endpoint.face());
                    //?} else {
                    /*
                    var handler = endpointEntity.getCapability(ForgeCapabilities.ITEM_HANDLER, endpoint.face()).orElse(null);
                    *///?}
                    if (handler != null) fallback.items(handler);
                }
                if (fluids.isEmpty()) {
                    //? if >=1.21 {
                    var handler = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, endpoint.face());
                    //?} else {
                    /*
                    var handler = endpointEntity.getCapability(ForgeCapabilities.FLUID_HANDLER, endpoint.face()).orElse(null);
                    *///?}
                    if (handler != null) fallback.fluids(handler);
                }
                if (!fallback.isEmpty()) break;
            }
        }
        var result = new ArrayList<InvGroup>();
        for (var group : groups.values()) {
            if (group.isEmpty()) continue;
            var entry = group.build();
            result.add(partial ? new InvGroup("available_" + entry.kind(), entry.items(), entry.emptySlots(),
                    entry.fluids(), entry.fluidCapacity()) : entry);
        }
        if (!fallback.isEmpty()) result.add(fallback.build());
        return result;
    }

    @Nullable
    private static String direction(Object trait) {
        Object io = Reflect.invoke(trait, "getHandlerIO");
        return io instanceof Enum<?> e ? switch (e.name()) {
            case "IN", "BOTH" -> "in";
            case "OUT" -> "out";
            default -> null;
        } : null;
    }

    private static void collectTraits(Object machine, Map<String, Builder> groups) {
        if (!(Reflect.invoke(machine, "getTraits") instanceof Collection<?> traits)) return;
        for (Object trait : traits) {
            String kind = direction(trait);
            if (kind == null) continue;
            var b = groups.get(kind);
            if (trait instanceof IItemHandler ih) b.items(ih);
            if (trait instanceof IFluidHandler fh) b.fluids(fh);
        }
    }

    /** Anything else: whatever its item/fluid capabilities expose (no in/out split known). */
    private static List<InvGroup> generic(BlockEntity be) {
        var b = new Builder("slots");
        var level = be.getLevel();
        if (level != null) {
            //? if >=1.21 {
            var pos = be.getBlockPos();
            var items = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, null);
            var fluids = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, null);
            //?} else {
            /*
            var items = be.getCapability(ForgeCapabilities.ITEM_HANDLER, null).orElse(null);
            var fluids = be.getCapability(ForgeCapabilities.FLUID_HANDLER, null).orElse(null);
            *///?}
            if (items != null) b.items(items);
            if (fluids != null) b.fluids(fluids);
        }
        return b.isEmpty() ? List.of() : List.of(b.build());
    }

    private InventoryReader() {}
}
