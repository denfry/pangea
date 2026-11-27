package io.github.denfry.pangea.api.event;

import io.github.denfry.pangea.api.world.ServerPlayer;

/** A player finished joining the server. Runs in the player's context. */
public interface PlayerJoinEvent extends Event {

    ServerPlayer player();
}
