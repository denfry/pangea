package io.github.denfry.pangea.api;

import java.util.Objects;

/**
 * The platform the runtime runs on.
 *
 * @param name platform name, for example {@code "paper"}, {@code "folia"}, {@code "fabric"} or
 *     {@code "velocity"}
 * @param environment a game server or a proxy
 * @param minecraftVersion the running Minecraft version, for example {@code "26.3"}; on a proxy, the
 *     newest version it accepts
 * @param regionized whether the server ticks regions on separate threads (Folia). Plugins must be
 *     correct either way; this is informational.
 */
public record PlatformInfo(String name, Environment environment, String minecraftVersion, boolean regionized) {

    public PlatformInfo {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(environment, "environment");
        Objects.requireNonNull(minecraftVersion, "minecraftVersion");
    }
}
