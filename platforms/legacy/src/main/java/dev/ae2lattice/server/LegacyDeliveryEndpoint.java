package dev.ae2lattice.server;

import java.util.Objects;

/** The adjacent endpoint that acknowledged a legacy interface push. */
public final class LegacyDeliveryEndpoint {
    public final String dimension;
    public final int x;
    public final int y;
    public final int z;

    public LegacyDeliveryEndpoint(String dimension, int x, int y, int z) {
        this.dimension = dimension;
        this.x = x;
        this.y = y;
        this.z = z;
    }

    @Override
    public boolean equals(Object object) {
        if (!(object instanceof LegacyDeliveryEndpoint)) return false;
        LegacyDeliveryEndpoint other = (LegacyDeliveryEndpoint) object;
        return x == other.x && y == other.y && z == other.z && dimension.equals(other.dimension);
    }

    @Override
    public int hashCode() {
        return Objects.hash(dimension, x, y, z);
    }
}
