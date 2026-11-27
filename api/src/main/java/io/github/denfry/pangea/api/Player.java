package io.github.denfry.pangea.api;

import java.util.UUID;
import net.kyori.adventure.audience.Audience;

/**
 * A connected player, on a game server ({@link io.github.denfry.pangea.api.world.ServerPlayer}) or
 * on a proxy ({@link io.github.denfry.pangea.api.proxy.ProxyPlayer}).
 *
 * <p>Threading: everything here, including the {@link Audience} methods, is safe from any thread.
 */
public interface Player extends Audience {

    UUID uuid();

    String name();

    /**
     * Checks a permission node through the platform's permission backend (Bukkit permissions,
     * LuckPerms, Fabric's or NeoForge's permission API, Velocity's permission providers). Defaults
     * for unset nodes come from the node's registration (see {@code Permission}); unregistered
     * nodes default to operators only.
     */
    boolean hasPermission(String node);
}
