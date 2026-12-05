package dev.ae2lattice.server;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import appeng.api.networking.crafting.ICraftingProvider;
//? if >=1.20 {
import appeng.helpers.patternprovider.PatternProviderLogic;
//?} else {
/*
import appeng.helpers.iface.PatternProviderLogic;
*///?}
import dev.ae2lattice.mixin.PatternProviderLogicAccessor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
//? if >=1.21 {
import net.neoforged.neoforge.capabilities.Capabilities;
//?} else {
/*
import net.minecraftforge.common.capabilities.ForgeCapabilities;
*///?}

/**
 * Figures out which block in the world a crafting provider is actually feeding.
 * Read-only: only looks at block states, block entities and capabilities.
 */
public final class MachineResolver {

    public record Location(ResourceKey<Level> dim, BlockPos pos) {}

    public record Target(Location endpoint, @Nullable Direction face, @Nullable Location machine, ItemStack icon, Component name,
            boolean multiblock, java.lang.ref.WeakReference<BlockEntity> endpointEntity,
            java.lang.ref.WeakReference<BlockEntity> machineEntity) {
        boolean sameAssociation(Target current) {
            return machine != null && endpoint.equals(current.endpoint) && face == current.face
                    && machine.equals(current.machine)
                    && endpointEntity.get() != null && endpointEntity.get() == current.endpointEntity.get()
                    && machineEntity.get() != null && machineEntity.get() == current.machineEntity.get();
        }
    }

    public static List<Target> resolve(ICraftingProvider provider) {
        return resolve(provider, false);
    }

    static List<Target> discover(ICraftingProvider provider) {
        return resolve(provider, true);
    }

    private static List<Target> resolve(ICraftingProvider provider, boolean includeDirectControllers) {
        var out = new ArrayList<Target>(2);
        try {
            if (provider instanceof PatternProviderLogic ppl) {
                var host = ((PatternProviderLogicAccessor) (Object) ppl).ae2lattice$getHost();
                BlockEntity be = host.getBlockEntity();
                if (be == null || be.isRemoved() || be.getLevel() == null) return out;
                Level level = be.getLevel();
                BlockPos pos = be.getBlockPos();
                boolean foundEndpoint = false;
                for (Direction dir : host.getTargets()) {
                    BlockPos adj = pos.relative(dir);
                    if (!level.isLoaded(adj)) {
                        foundEndpoint = true;
                        out.add(unresolved(level, adj, dir.getOpposite(), null));
                        continue;
                    }
                    BlockEntity abe = level.getBlockEntity(adj);
                    if (abe == null) continue;
                    var side = dir.getOpposite();
                    // provider -> ME interface of a subnet -> storage bus(es) -> the real machine
                    var viaSubnet = throughSubnet(level, abe, side, ppl.getGrid());
                    if (viaSubnet != null) {
                        foundEndpoint = true;
                        out.addAll(viaSubnet);
                        continue;
                    }
                    //? if >=1.21 {
                    boolean accepts = level.getCapability(Capabilities.ItemHandler.BLOCK, adj, side) != null
                            || level.getCapability(Capabilities.FluidHandler.BLOCK, adj, side) != null;
                    //?} else {
                    /*
                    boolean accepts = abe.getCapability(ForgeCapabilities.ITEM_HANDLER, side).isPresent()
                            || abe.getCapability(ForgeCapabilities.FLUID_HANDLER, side).isPresent();
                    *///?}
                    if (!accepts && !(includeDirectControllers && GregTech.isController(GregTech.machine(abe)))) {
                        continue;
                    }
                    foundEndpoint = true;
                    out.addAll(resolveEndpoint(level, adj, side, null));
                }
                if (!foundEndpoint) out.addAll(resolveEndpoint(level, pos, null, null));
            } else {
                // Non-AE2 providers, e.g. GregTech's ME Pattern Buffer (a multiblock part).
                var lvl = Reflect.invoke(provider, "getLevel");
                var p = Reflect.invoke(provider, "getPos");
                if (lvl instanceof Level level && p instanceof BlockPos pos) {
                    out.addAll(resolveEndpoint(level, pos, null, null));
                }
            }
        } catch (Throwable ignored) {
            // never let observation break crafting
        }
        return out;
    }

    /**
     * Subnet setups: the provider feeds an ME interface on a separate network, whose storage buses face the actual
     * machine (e.g. an EBF's input bus + fluid hatch). Follow that, read-only, to the blocks those buses face.
     */
    @Nullable
    private static List<Target> throughSubnet(Level level, BlockEntity adjacent, Direction faceTowardProvider,
            @Nullable appeng.api.networking.IGrid providerGrid) {
        Object candidate = adjacent;
        if (adjacent instanceof appeng.api.parts.IPartHost ph) {
            var part = ph.getPart(faceTowardProvider);
            if (part != null) candidate = part;
        }
        if (!(candidate instanceof appeng.helpers.InterfaceLogicHost)
                || !(candidate instanceof appeng.api.networking.security.IActionHost ah)) return null;
        var node = ah.getActionableNode();
        var grid = node == null ? null : node.getGrid();
        if (grid == null || grid == providerGrid) return null; // same network: not a subnet setup
        Component ifaceName = customName(candidate); // e.g. renamed in an anvil: "Kanthal EBF"
        var res = new ArrayList<Target>();
        var visited = new java.util.HashSet<java.util.Map.Entry<BlockPos, Direction>>();
        for (var cls : grid.getMachineClasses()) {
            if (!appeng.parts.storagebus.StorageBusPart.class.isAssignableFrom(cls)) continue;
            for (var n : grid.getMachineNodes(cls)) {
                if (!(n.getOwner() instanceof appeng.parts.storagebus.StorageBusPart bus)) continue;
                var busBe = bus.getBlockEntity();
                if (busBe == null || bus.getSide() == null) continue;
                BlockPos tpos = busBe.getBlockPos().relative(bus.getSide());
                var face = bus.getSide().getOpposite();
                if (visited.add(java.util.Map.entry(tpos.immutable(), face))) {
                    res.addAll(resolveEndpoint(level, tpos, face, ifaceName));
                }
            }
        }
        return res.isEmpty() ? null : res;
    }

    static List<Target> resolveEndpoint(Level level, BlockPos endpoint, @Nullable Direction face,
            @Nullable Component interfaceName) {
        if (!level.isLoaded(endpoint)) return List.of(unresolved(level, endpoint, face, null));
        var be = level.getBlockEntity(endpoint);
        var machine = GregTech.machine(be);
        if (GregTech.isPart(machine)) {
            var targets = new ArrayList<Target>();
            for (var pos : GregTech.controllers(level, endpoint, machine)) {
                targets.add(describe(level, endpoint, face, pos, null, true));
            }
            if (targets.isEmpty() || GregTech.hasUnloadedController(level, machine)) {
                targets.add(unresolved(level, endpoint, face, be));
            }
            return targets;
        }
        boolean controller = GregTech.isController(machine);
        return List.of(describe(level, endpoint, face, endpoint, controller ? null : interfaceName, controller));
    }

    private static Target unresolved(Level level, BlockPos endpoint, @Nullable Direction face,
            @Nullable BlockEntity entity) {
        return new Target(new Location(level.dimension(), endpoint.immutable()), face, null, ItemStack.EMPTY,
                Component.empty(), true, new java.lang.ref.WeakReference<>(entity),
                new java.lang.ref.WeakReference<>(null));
    }

    private static Target describe(Level level, BlockPos endpoint, @Nullable Direction face, BlockPos pos,
            @Nullable Component interfaceName, boolean multiblock) {
        var state = level.getBlockState(pos);
        ItemStack icon;
        try {
            icon = state.getBlock().getCloneItemStack(level, pos, state);
        } catch (Throwable t) {
            icon = ItemStack.EMPTY;
        }
        if (icon.isEmpty()) icon = new ItemStack(state.getBlock());
        Component name = icon.isEmpty() ? state.getBlock().getName() : icon.getHoverName();
        // a custom (anvil) name on the block wins
        var custom = customName(level.getBlockEntity(pos));
        if (custom != null) name = custom;
        return new Target(new Location(level.dimension(), endpoint.immutable()), face,
                new Location(level.dimension(), pos.immutable()), singleIcon(icon),
                interfaceName != null ? interfaceName : name, multiblock,
                new java.lang.ref.WeakReference<>(level.getBlockEntity(endpoint)),
                new java.lang.ref.WeakReference<>(level.getBlockEntity(pos)));
    }

    /** Custom name given in an anvil (blocks, AE2 parts, GregTech machines), if any. */
    @Nullable
    private static Component customName(@Nullable Object o) {
        if (o == null) return null;
        if (o instanceof net.minecraft.world.Nameable n && n.hasCustomName()) return n.getCustomName();
        // AE2 parts / GT machines expose it without implementing Nameable
        if (Reflect.invoke(o, "hasCustomName") instanceof Boolean b && b && Reflect.invoke(o, "getCustomName") instanceof Component c) return c;
        var mm = Reflect.invoke(o, "getMetaMachine");
        if (mm != null && Reflect.invoke(mm, "hasCustomName") instanceof Boolean b2 && b2
                && Reflect.invoke(mm, "getCustomName") instanceof Component c2) return c2;
        return null;
    }

    private static ItemStack singleIcon(ItemStack icon) {
        var copy = icon.copy();
        copy.setCount(1);
        return copy;
    }

    private MachineResolver() {}
}
