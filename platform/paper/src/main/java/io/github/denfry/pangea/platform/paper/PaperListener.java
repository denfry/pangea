package io.github.denfry.pangea.platform.paper;

import io.github.denfry.pangea.runtime.PangeaRuntime;
import io.github.denfry.pangea.runtime.event.PlayerEvents;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

/** Forwards Bukkit events to Pangea. Bukkit already calls them in the player's context (also on Folia). */
final class PaperListener implements Listener {

    private final PangeaRuntime runtime;
    private final PaperPlayers players;

    PaperListener(PangeaRuntime runtime, PaperPlayers players) {
        this.runtime = runtime;
        this.players = players;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        runtime.events().post(new PlayerEvents.Join(players.get(event.getPlayer())));
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        runtime.events().post(new PlayerEvents.Quit(players.get(event.getPlayer())));
        players.remove(event.getPlayer());
    }
}
