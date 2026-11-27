package io.github.denfry.pangea.api;

import java.util.Objects;

/**
 * The platform the runtime runs on.
 *
 * @param name platform name, for example {@code "paper"}, {@code "folia"} or {@code "fabric"}
 * @param minecraftVersion the running Minecraft version, for example {@code "26.3"}
 * @param regionized whether the server ticks regions on separate threads (Folia). Plugins must be
 *     correct either way; this is informational.
 */
public record PlatformInfo(String name, String minecraftVersion, boolean regionized) {

    public PlatformInfo {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(minecraftVersion, "minecraftVersion");
    }
}
