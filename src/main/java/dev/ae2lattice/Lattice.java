package dev.ae2lattice;

import com.mojang.logging.LogUtils;
import dev.ae2lattice.net.LatticeNetwork;
import dev.ae2lattice.server.ServerHooks;
//? if >=1.21 {
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
//?} else {
/*
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
*///?}
import org.slf4j.Logger;

@Mod(Lattice.MOD_ID)
public class Lattice {
    public static final String MOD_ID = "ae2lattice";
    public static final Logger LOG = LogUtils.getLogger();

    //? if >=1.21 {
    public Lattice(IEventBus modBus, ModContainer container) {
    //?} else if >=1.19 {
    /*
    public Lattice(FMLJavaModLoadingContext container) {
        IEventBus modBus = container.getModEventBus();
    *///?} else {
    /*
    public Lattice() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        var container = net.minecraftforge.fml.ModLoadingContext.get();
    *///?}
        container.registerConfig(ModConfig.Type.CLIENT, LatticeConfig.CLIENT_SPEC);
        container.registerConfig(ModConfig.Type.SERVER, LatticeConfig.SERVER_SPEC);
        //? if >=1.21 {
        modBus.addListener(LatticeNetwork::register);
        NeoForge.EVENT_BUS.register(ServerHooks.class);
        //?} else {
        /*
        LatticeNetwork.register();
        if (FMLEnvironment.dist == Dist.CLIENT) {
            dev.ae2lattice.client.ClientInit.register(modBus);
        }
        MinecraftForge.EVENT_BUS.register(ServerHooks.class);
        *///?}
        modBus.addListener(this::commonSetup);
    }

    /** Load the hooked AE2 classes now, so an incompatible AE2 version fails loudly at startup, not mid-craft. */
    private void commonSetup(FMLCommonSetupEvent e) {
        String[] hooked = {
                "appeng.crafting.execution.CraftingCpuLogic",
                "appeng.crafting.execution.ExecutingCraftingJob",
                "appeng.crafting.execution.ExecutingCraftingJob$TaskProgress",
                "appeng.menu.me.crafting.CraftingCPUMenu",
                //? if >=1.20 {
                "appeng.helpers.patternprovider.PatternProviderLogic",
                //?} else {
                /*
                "appeng.helpers.iface.PatternProviderLogic",
                *///?}
                "appeng.me.service.CraftingService",
        };
        int ok = 0;
        for (var name : hooked) {
            try {
                Class.forName(name, true, Lattice.class.getClassLoader());
                ok++;
            } catch (Throwable t) {
                LOG.error("Lattice: could not hook {} - the tree view will not work with this AE2 version", name, t);
            }
        }
        LOG.info("Lattice: {}/{} AE2 hooks applied", ok, hooked.length);
    }
}
