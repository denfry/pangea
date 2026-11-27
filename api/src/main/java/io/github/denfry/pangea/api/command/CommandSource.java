package io.github.denfry.pangea.api.command;

import io.github.denfry.pangea.api.Player;
import io.github.denfry.pangea.api.proxy.ProxyPlayer;
import io.github.denfry.pangea.api.world.ServerPlayer;
import java.util.Optional;
import net.kyori.adventure.audience.Audience;

/** Whoever runs a command: a player, the console, or another platform source. */
public interface CommandSource extends Audience {

    /** The player running the command, if it is a player. */
    Optional<Player> player();

    /** The player running the command, if it is a player on a game server. */
    default Optional<ServerPlayer> serverPlayer() {
        return player().filter(ServerPlayer.class::isInstance).map(ServerPlayer.class::cast);
    }

    /** The player running the command, if it is a player on a proxy. */
    default Optional<ProxyPlayer> proxyPlayer() {
        return player().filter(ProxyPlayer.class::isInstance).map(ProxyPlayer.class::cast);
    }

    boolean hasPermission(String node);
}
