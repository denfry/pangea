package io.github.denfry.pangea.platform.modded;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * One Pangea handle per online player, from the join event until after the quit event. Handles
 * follow the vanilla {@link ServerPlayer} object across respawns, which replace it.
 */
final class ModdedPlayers {

    private final MinecraftServer server;
    private final LoaderHooks hooks;
    private final ModdedPermissions permissions;
    private final Map<UUID, ModdedServerPlayer> online = new ConcurrentHashMap<>();

    ModdedPlayers(MinecraftServer server, LoaderHooks hooks, ModdedPermissions permissions) {
        this.server = server;
        this.hooks = hooks;
        this.permissions = permissions;
    }

    ModdedServerPlayer get(ServerPlayer player) {
        return online.computeIfAbsent(player.getUUID(),
                id -> new ModdedServerPlayer(server, player, hooks, permissions));
    }

    void remove(UUID id) {
        ModdedServerPlayer handle = online.remove(id);
        if (handle != null) {
            handle.retire();
        }
    }
}
