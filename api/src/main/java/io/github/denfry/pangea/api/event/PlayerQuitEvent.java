package io.github.denfry.pangea.api.event;

import io.github.denfry.pangea.api.world.ServerPlayer;

/** A player is leaving the server. Runs in the player's context, before the player is removed. */
public interface PlayerQuitEvent extends Event {

    ServerPlayer player();
}
