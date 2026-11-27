package io.github.denfry.pangea.api.world;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * An immutable position in a world. A value type: safe to keep, compare and pass between threads.
 *
 * @param world the world's resource key, for example {@code "minecraft:overworld"}
 */
public record Location(String world, double x, double y, double z, float yaw, float pitch) {

    private static final Pattern WORLD_KEY = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");

    public Location {
        Objects.requireNonNull(world, "world");
        if (!WORLD_KEY.matcher(world).matches()) {
            throw new IllegalArgumentException("Not a world key: " + world);
        }
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) {
            throw new IllegalArgumentException("Coordinates must be finite");
        }
        if (!Float.isFinite(yaw) || !Float.isFinite(pitch)) {
            throw new IllegalArgumentException("Rotation must be finite");
        }
    }

    public int blockX() {
        return (int) Math.floor(x);
    }

    public int blockZ() {
        return (int) Math.floor(z);
    }

    /** Chunk coordinate containing this location; used to pick the owning region. */
    public int chunkX() {
        return blockX() >> 4;
    }

    public int chunkZ() {
        return blockZ() >> 4;
    }
}
