package dev.ae2lattice.legacy;

import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.Collections;
import java.util.EnumSet;
import java.util.function.BooleanSupplier;

import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.helpers.DualityInterface;
import appeng.helpers.IInterfaceHost;
import appeng.me.helpers.AENetworkProxy;
import appeng.me.helpers.IGridProxyable;
import dev.ae2lattice.server.LegacyDeliveryCapture;
import dev.ae2lattice.server.LegacyDeliveryEndpoint;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;

final class DispatchFixture {
    static DualityInterface interfaceFacing(TileEntity source, EnumSet<?> faces) {
        IInterfaceHost host = (IInterfaceHost) Proxy.newProxyInstance(
                IInterfaceHost.class.getClassLoader(), new Class<?>[]{IInterfaceHost.class, IGridProxyable.class},
                (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "getTargets": return faces.clone();
                        case "getTileEntity": return source;
                        case "saveChanges": return null;
                        default: throw new UnsupportedOperationException(method.toString());
                    }
                });
        AENetworkProxy activeProxy = new AENetworkProxy((IGridProxyable) host, "fixture", ItemStack.EMPTY, false) {
            @Override public boolean isActive() { return true; }
        };
        return new DualityInterface(activeProxy, host);
    }

    static ICraftingPatternDetails pattern() {
        return (ICraftingPatternDetails) Proxy.newProxyInstance(ICraftingPatternDetails.class.getClassLoader(),
                new Class<?>[]{ICraftingPatternDetails.class}, (proxy, method, args) -> {
                    if ("equals".equals(method.getName())) return proxy == args[0];
                    throw new UnsupportedOperationException(method.toString());
                });
    }

    static void verify(DualityInterface medium, ICraftingPatternDetails pattern,
            BooleanSupplier push, LegacyDeliveryEndpoint expected) {
        try {
            Field patterns = DualityInterface.class.getDeclaredField("craftingList");
            patterns.setAccessible(true);
            patterns.set(medium, Collections.emptyList());
            try (LegacyDeliveryCapture rejected = new LegacyDeliveryCapture(medium)) {
                if (push.getAsBoolean() || rejected.endpoint() != null) {
                    throw new IllegalStateException("Rejected interface dispatch reported a destination");
                }
            }
            patterns.set(medium, Collections.singletonList(pattern));
            try (LegacyDeliveryCapture accepted = new LegacyDeliveryCapture(medium)) {
                if (!push.getAsBoolean() || !expected.equals(accepted.endpoint())) {
                    throw new IllegalStateException("Real interface dispatch did not capture the loaded destination");
                }
            }
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Failed to seed interface fixture patterns", exception);
        }
    }

    private DispatchFixture() {}
}
