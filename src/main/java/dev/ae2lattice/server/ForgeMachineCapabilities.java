//? if <1.21 {
/*
package dev.ae2lattice.server;

import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.items.IItemHandler;

final class ForgeMachineCapabilities {
    static Capability<IItemHandler> items() {
        //? if >=1.19 {
        return net.minecraftforge.common.capabilities.ForgeCapabilities.ITEM_HANDLER;
        //?} else {
        return net.minecraftforge.items.CapabilityItemHandler.ITEM_HANDLER_CAPABILITY;
        //?}
    }

    static Capability<IFluidHandler> fluids() {
        //? if >=1.19 {
        return net.minecraftforge.common.capabilities.ForgeCapabilities.FLUID_HANDLER;
        //?} else {
        return net.minecraftforge.fluids.capability.CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY;
        //?}
    }

    private ForgeMachineCapabilities() {}
}
*///?}
