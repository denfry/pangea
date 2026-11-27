package io.github.denfry.pangea.platform.fabric;

import io.github.denfry.pangea.api.command.Permission;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.fabric.api.permission.v1.PermissionContextOwner;
import net.minecraft.resources.Identifier;
import net.minecraft.server.permissions.PermissionLevel;

/**
 * Checks Pangea permission nodes through Fabric's permission API, so LuckPerms and other providers
 * answer them. Node {@code homes.use} becomes permission {@code homes:use}. Without a provider, the
 * node's declared default applies; "operators" means vanilla permission level 2.
 */
final class FabricPermissions {

    private volatile Map<String, Permission.Default> defaults = Map.of();

    void update(Collection<Permission> declared) {
        Map<String, Permission.Default> next = new HashMap<>();
        for (Permission permission : declared) {
            next.putIfAbsent(permission.node(), permission.fallback());
        }
        defaults = Map.copyOf(next);
    }

    boolean check(PermissionContextOwner owner, String node) {
        Identifier id = identifier(node);
        return switch (defaults.getOrDefault(node, Permission.Default.OPERATORS)) {
            case EVERYONE -> owner.checkPermission(id, true);
            case NOBODY -> owner.checkPermission(id, false);
            case OPERATORS -> owner.checkPermission(id, PermissionLevel.GAMEMASTERS);
        };
    }

    static Identifier identifier(String node) {
        int dot = node.indexOf('.');
        if (dot <= 0 || dot == node.length() - 1) {
            throw new IllegalArgumentException("Permission node needs at least two parts: " + node);
        }
        return Identifier.fromNamespaceAndPath(node.substring(0, dot), node.substring(dot + 1));
    }
}
