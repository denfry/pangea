package io.github.denfry.pangea.platform.velocity;

import com.velocitypowered.api.command.CommandSource;
import com.velocitypowered.api.permission.Tristate;
import com.velocitypowered.api.proxy.ConsoleCommandSource;
import io.github.denfry.pangea.api.command.Permission;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

/**
 * Checks Pangea permission nodes through Velocity's permission providers (LuckPerms and others).
 * When a provider has no value, the node's declared default applies. A proxy has no operators, so
 * "operators" means the console only.
 */
final class VelocityPermissions {

    private volatile Map<String, Permission.Default> defaults = Map.of();

    void update(Collection<Permission> declared) {
        Map<String, Permission.Default> next = new HashMap<>();
        for (Permission permission : declared) {
            next.putIfAbsent(permission.node(), permission.fallback());
        }
        defaults = Map.copyOf(next);
    }

    boolean check(CommandSource source, String node) {
        Tristate value = source.getPermissionValue(node);
        if (value != Tristate.UNDEFINED) {
            return value.asBoolean();
        }
        return switch (defaults.getOrDefault(node, Permission.Default.OPERATORS)) {
            case EVERYONE -> true;
            case NOBODY -> false;
            case OPERATORS -> source instanceof ConsoleCommandSource;
        };
    }
}
