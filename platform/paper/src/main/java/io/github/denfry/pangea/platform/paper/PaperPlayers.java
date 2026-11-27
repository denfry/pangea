package io.github.denfry.pangea.platform.paper;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.entity.Player;

/** One Pangea handle per online player, so plugins can compare and keep handles while the player is online. */
final class PaperPlayers {

    private final Map<UUID, PaperServerPlayer> online = new ConcurrentHashMap<>();

    PaperServerPlayer get(Player player) {
        return online.compute(player.getUniqueId(), (id, existing) ->
                existing != null && existing.bukkit() == player ? existing : new PaperServerPlayer(player));
    }

    void remove(Player player) {
        online.remove(player.getUniqueId());
    }
}
