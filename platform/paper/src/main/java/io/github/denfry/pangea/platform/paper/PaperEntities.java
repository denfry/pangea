package io.github.denfry.pangea.platform.paper;

import io.github.denfry.pangea.api.world.Entity;
import io.github.denfry.pangea.api.world.Location;

/** Conversions between Pangea and Bukkit world types. */
final class PaperEntities {

    private PaperEntities() {}

    /** Pangea entities on Paper always wrap a Bukkit entity. */
    interface Handle {
        org.bukkit.entity.Entity bukkit();
    }

    static org.bukkit.entity.Entity bukkit(Entity entity) {
        if (entity instanceof Handle handle) {
            return handle.bukkit();
        }
        throw new IllegalArgumentException("Not an entity of this platform: " + entity);
    }

    static Location location(org.bukkit.Location location) {
        return new Location(location.getWorld().getKey().asString(), location.getX(), location.getY(),
                location.getZ(), location.getYaw(), location.getPitch());
    }
}
