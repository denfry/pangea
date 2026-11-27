package io.github.denfry.pangea.platform.modded;

import io.github.denfry.pangea.api.data.PersistentData;
import io.github.denfry.pangea.api.world.Location;
import io.github.denfry.pangea.runtime.data.EncodedPersistentData;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.audience.ForwardingAudience;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

final class ModdedServerPlayer implements io.github.denfry.pangea.api.world.ServerPlayer, ForwardingAudience.Single {

    private final MinecraftServer server;
    private final UUID uuid;
    private final String name;
    private final LoaderHooks hooks;
    private final ModdedPermissions permissions;
    private final PersistentData data;
    /** The vanilla player object, or null once the player has left. */
    private volatile ServerPlayer current;

    ModdedServerPlayer(MinecraftServer server, ServerPlayer player, LoaderHooks hooks, ModdedPermissions permissions) {
        this.server = server;
        this.hooks = hooks;
        this.uuid = player.getUUID();
        this.name = player.getGameProfile().name();
        this.permissions = permissions;
        this.current = player;
        this.data = new EncodedPersistentData(new LoaderStore());
    }

    /** Called after the quit event: from then on the handle is offline. */
    void retire() {
        current = null;
    }

    boolean isOnline() {
        return current() != null;
    }

    /**
     * The current vanilla player object, or null when offline. The handle keeps the object it was
     * created with, because a loader's join event may run before the player is in the player list
     * (Fabric's does).
     * Vanilla replaces the object on respawn; the replacement is found by UUID.
     */
    private ServerPlayer current() {
        ServerPlayer player = current;
        if (player != null && player.isRemoved()) {
            ServerPlayer replacement = server.getPlayerList().getPlayer(uuid);
            if (replacement != null && replacement != player) {
                current = replacement;
                return replacement;
            }
        }
        return player;
    }

    private ServerPlayer handle() {
        ServerPlayer player = current();
        if (player == null) {
            throw new IllegalStateException(name + " is not online");
        }
        return player;
    }

    @Override
    public Audience audience() {
        ServerPlayer player = current();
        // adventure-platform-fabric / -neoforge make every ServerPlayer an Audience at runtime.
        return player == null ? Audience.empty() : (Audience) (Object) player;
    }

    @Override
    public UUID uuid() {
        return uuid;
    }

    @Override
    public String name() {
        return name;
    }

    @Override
    public Location location() {
        return ModdedWorlds.location(handle());
    }

    @Override
    public boolean hasPermission(String node) {
        ServerPlayer player = current();
        return player != null && permissions.check(player, node);
    }

    @Override
    public PersistentData data() {
        return data;
    }

    @Override
    public CompletableFuture<Boolean> teleport(Location target) {
        if (server.isSameThread()) {
            return CompletableFuture.completedFuture(teleportNow(target));
        }
        return server.submit(() -> teleportNow(target));
    }

    private boolean teleportNow(Location target) {
        ServerPlayer player = current();
        ServerLevel level = server.getLevel(ModdedWorlds.key(target.world()));
        if (player == null || level == null) {
            return false;
        }
        return player.teleportTo(level, target.x(), target.y(), target.z(), Set.of(), target.yaw(), target.pitch(),
                false);
    }

    @Override
    public String toString() {
        return "ModdedServerPlayer[" + name + "]";
    }

    /** All Pangea values of the player in one map, stored wherever the loader keeps player data. */
    private final class LoaderStore implements EncodedPersistentData.Store {
        @Override
        public Optional<String> get(String id) {
            return Optional.ofNullable(hooks.readData(handle()).get(id));
        }

        @Override
        public void put(String id, String encoded) {
            ServerPlayer player = handle();
            Map<String, String> values = new HashMap<>(hooks.readData(player));
            values.put(id, encoded);
            hooks.writeData(player, Map.copyOf(values));
        }

        @Override
        public void remove(String id) {
            ServerPlayer player = handle();
            Map<String, String> values = hooks.readData(player);
            if (values.containsKey(id)) {
                Map<String, String> next = new HashMap<>(values);
                next.remove(id);
                hooks.writeData(player, Map.copyOf(next));
            }
        }
    }
}
