package io.github.denfry.pangea.platform.modded;

import io.github.denfry.pangea.api.world.Location;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/** Conversions between Pangea locations and vanilla levels. */
final class ModdedWorlds {

    private ModdedWorlds() {}

    static ResourceKey<Level> key(String world) {
        return ResourceKey.create(Registries.DIMENSION, Identifier.parse(world));
    }

    static Location location(net.minecraft.world.entity.Entity entity) {
        return new Location(entity.level().dimension().identifier().toString(), entity.getX(), entity.getY(),
                entity.getZ(), entity.getYRot(), entity.getXRot());
    }
}
