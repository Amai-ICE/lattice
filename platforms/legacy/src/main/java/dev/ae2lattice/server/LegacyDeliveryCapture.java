package dev.ae2lattice.server;

/** Associates an interface's acceptance with the CPU call that dispatched it. */
public final class LegacyDeliveryCapture implements AutoCloseable {
    private static final ThreadLocal<LegacyDeliveryCapture> CURRENT = new ThreadLocal<>();

    private final Object medium;
    private final LegacyDeliveryCapture parent;
    private LegacyDeliveryEndpoint endpoint;

    public LegacyDeliveryCapture(Object medium) {
        this.medium = medium;
        this.parent = CURRENT.get();
        CURRENT.set(this);
    }

    public static void accepted(Object medium, LegacyDeliveryEndpoint endpoint) {
        LegacyDeliveryCapture capture = CURRENT.get();
        if (capture != null && capture.medium == medium) capture.endpoint = endpoint;
    }

    public LegacyDeliveryEndpoint endpoint() {
        return endpoint;
    }

    @Override
    public void close() {
        if (parent == null) CURRENT.remove();
        else CURRENT.set(parent);
    }
}
