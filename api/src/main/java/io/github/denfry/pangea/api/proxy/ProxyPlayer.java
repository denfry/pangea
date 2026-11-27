package io.github.denfry.pangea.api.proxy;

import io.github.denfry.pangea.api.Player;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/** A player connected to the proxy. Safe to use from any thread. */
public interface ProxyPlayer extends Player {

    /** The backend server the player is on, by the name the proxy configuration gives it. */
    Optional<String> currentServer();

    /**
     * Sends the player to another backend server.
     *
     * @param server a server name from the proxy configuration
     * @return completes with {@code true} once the player is on {@code server}, {@code false} if the
     *     server is unknown, refused the player, or the player left
     */
    CompletableFuture<Boolean> connect(String server);
}
