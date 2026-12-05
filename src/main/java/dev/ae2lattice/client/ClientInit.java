package dev.ae2lattice.client;

//? if >=1.21 {
import dev.ae2lattice.Lattice;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterClientTooltipComponentFactoriesEvent;
import net.neoforged.neoforge.common.NeoForge;
//?} else {
/*
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.common.MinecraftForge;
*///?}

//? if >=1.19 <1.21 {
/*
import net.minecraftforge.client.event.RegisterClientTooltipComponentFactoriesEvent;
*///?}

//? if >=1.21 {
@Mod(value = Lattice.MOD_ID, dist = Dist.CLIENT)
//?}
public final class ClientInit {
    //? if >=1.21 {
    public ClientInit(IEventBus modBus) {
        NeoForge.EVENT_BUS.register(TreeOverlay.class);
        NeoForge.EVENT_BUS.register(Highlighter.class);
    //?} else {
    /*
    public static void register(IEventBus modBus) {
        MinecraftForge.EVENT_BUS.register(TreeOverlay.class);
        MinecraftForge.EVENT_BUS.register(Highlighter.class);
    *///?}
        LatticeBench.init();
        //? if >=1.21 {
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> ClientState.reset());
        //?} else if >=1.19 {
        /*
        MinecraftForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> ClientState.reset());
        *///?} else {
        /*
        MinecraftForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggedOutEvent e) -> ClientState.reset());
        *///?}
        //? if >=1.19 {
        modBus.addListener((RegisterClientTooltipComponentFactoriesEvent e) ->
                e.register(IconLine.class, IconLine.Client::new));
        //?}
    }
}
