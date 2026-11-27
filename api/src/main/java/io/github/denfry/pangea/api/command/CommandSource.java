package io.github.denfry.pangea.api.command;

import io.github.denfry.pangea.api.world.ServerPlayer;
import java.util.Optional;
import net.kyori.adventure.audience.Audience;

/** Whoever runs a command: a player, the console, or another platform source. */
public interface CommandSource extends Audience {

    /** The player running the command, if it is a player. */
    Optional<ServerPlayer> player();

    boolean hasPermission(String node);
}
