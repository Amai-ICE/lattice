package dev.ae2lattice.client;

import dev.ae2lattice.Lattice;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterClientTooltipComponentFactoriesEvent;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value = Lattice.MOD_ID, dist = Dist.CLIENT)
public final class ClientInit {
    public ClientInit(IEventBus modBus) {
        NeoForge.EVENT_BUS.register(TreeOverlay.class);
        NeoForge.EVENT_BUS.register(Highlighter.class);
        LatticeBench.init();
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> ClientState.reset());
        modBus.addListener((RegisterClientTooltipComponentFactoriesEvent e) ->
                e.register(IconLine.class, IconLine.Client::new));
    }
}
