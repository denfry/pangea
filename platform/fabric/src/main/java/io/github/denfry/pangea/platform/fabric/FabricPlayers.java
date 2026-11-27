package io.github.denfry.pangea.platform.fabric;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * One Pangea handle per online player. Handles look the vanilla player up by UUID on every call,
 * because vanilla replaces the {@link ServerPlayer} object on respawn.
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
        return online.computeIfAbsent(player.getUUID(),
                id -> new FabricServerPlayer(server, id, player.getGameProfile().name(), permissions));
    }

    void remove(UUID id) {
        online.remove(id);
    }
}
