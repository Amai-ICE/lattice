package dev.ae2lattice.server;

import appeng.api.networking.crafting.ICraftingPatternDetails;
import org.jetbrains.annotations.Nullable;

public interface LegacyCpuAccess {
    void ae2lattice$recordDelivery(ICraftingPatternDetails pattern, LegacyDeliveryEndpoint endpoint);

    @Nullable LegacyJobSnapshot ae2lattice$snapshot();
}
