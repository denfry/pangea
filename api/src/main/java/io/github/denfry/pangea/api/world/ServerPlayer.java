package io.github.denfry.pangea.api.world;

import io.github.denfry.pangea.api.data.PersistentData;
import java.util.concurrent.CompletableFuture;
import net.kyori.adventure.audience.Audience;

/**
 * A player on a game server.
 *
 * <p>Threading: {@link #uuid()}, {@link #name()}, {@link #hasPermission(String)} and the
 * {@link Audience} methods (messages, titles, sounds) are safe from any thread. Position, data and
 * teleporting belong to the player's execution context.
 */
public interface ServerPlayer extends Entity, Audience {

    String name();

    /**
     * Checks a permission node through the platform's permission backend (Bukkit permissions,
     * LuckPerms, Fabric's permission API...). Defaults for unset nodes come from the node's
     * registration (see {@code Permission}); unregistered nodes default to operators only.
     */
    boolean hasPermission(String node);

    /** Persistent data stored on this player; survives restarts and death. Player context only. */
    PersistentData data();

    /**
     * Teleports the player, possibly across worlds.
     *
     * <p>Asynchronous on every platform: the target may be owned by another region (Folia) or need
     * a chunk load. Call from the player's context.
     *
     * @return completes with {@code true} once the player is at {@code target}, {@code false} if
     *     the platform refused (for example the player left or the world is not loaded)
     */
    CompletableFuture<Boolean> teleport(Location target);
}
