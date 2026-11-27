package io.github.denfry.pangea.platform.paper;

import io.github.denfry.pangea.api.data.PersistentData;
import io.github.denfry.pangea.api.world.Location;
import io.github.denfry.pangea.api.world.ServerPlayer;
import io.github.denfry.pangea.runtime.data.EncodedPersistentData;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.audience.ForwardingAudience;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

final class PaperServerPlayer implements ServerPlayer, ForwardingAudience.Single, PaperEntities.Handle {

    private final Player player;
    private final PersistentData data;

    PaperServerPlayer(Player player) {
        this.player = player;
        this.data = new EncodedPersistentData(new PdcStore(player));
    }

    @Override
    public Player bukkit() {
        return player;
    }

    @Override
    public Audience audience() {
        return player;
    }

    @Override
    public UUID uuid() {
        return player.getUniqueId();
    }

    @Override
    public String name() {
        return player.getName();
    }

    @Override
    public Location location() {
        return PaperEntities.location(player.getLocation());
    }

    @Override
    public boolean hasPermission(String node) {
        return player.hasPermission(node);
    }

    @Override
    public PersistentData data() {
        return data;
    }

    @Override
    public CompletableFuture<Boolean> teleport(Location target) {
        World world = player.getServer().getWorld(NamespacedKey.fromString(target.world()));
        if (world == null || !player.isOnline()) {
            return CompletableFuture.completedFuture(false);
        }
        return player.teleportAsync(new org.bukkit.Location(world, target.x(), target.y(), target.z(),
                target.yaw(), target.pitch()));
    }

    @Override
    public String toString() {
        return "PaperServerPlayer[" + player.getName() + "]";
    }

    /** Pangea values live in the player's persistent data container under the key's own namespace. */
    private record PdcStore(Player player) implements EncodedPersistentData.Store {
        @Override
        public Optional<String> get(String id) {
            return Optional.ofNullable(container().get(key(id), PersistentDataType.STRING));
        }

        @Override
        public void put(String id, String encoded) {
            container().set(key(id), PersistentDataType.STRING, encoded);
        }

        @Override
        public void remove(String id) {
            container().remove(key(id));
        }

        private PersistentDataContainer container() {
            return player.getPersistentDataContainer();
        }

        private static NamespacedKey key(String id) {
            NamespacedKey key = NamespacedKey.fromString(id);
            if (key == null) {
                throw new IllegalArgumentException("Not a valid data key: " + id);
            }
            return key;
        }
    }
}
