package io.github.denfry.pangea.platform.fabric;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * One Pangea handle per online player, from the join event until after the quit event. Handles
 * follow the vanilla {@link ServerPlayer} object across respawns, which replace it.
 */
final class FabricPlayers {

    private final MinecraftServer server;
    private final Map<UUID, FabricServerPlayer> online = new ConcurrentHashMap<>();
    private volatile FabricPermissions permissions;

    FabricPlayers(MinecraftServer server) {
        this.server = server;
    }

    void permissions(FabricPermissions permissions) {
        this.permissions = permissions;
    }

    FabricServerPlayer get(ServerPlayer player) {
        return online.computeIfAbsent(player.getUUID(), id -> new FabricServerPlayer(server, player, permissions));
    }

    void remove(UUID id) {
        FabricServerPlayer handle = online.remove(id);
        if (handle != null) {
            handle.retire();
        }
    }
}
