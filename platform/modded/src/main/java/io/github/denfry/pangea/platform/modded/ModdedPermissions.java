package io.github.denfry.pangea.platform.modded;

import io.github.denfry.pangea.api.command.Permission;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.level.ServerPlayer;

/**
 * Pangea permission checks on a mod loader: the declared default of each node, handed to the
 * loader's permission system. An undeclared node defaults to operators only.
 */
final class ModdedPermissions {

    private final LoaderHooks hooks;
    private volatile Map<String, Permission.Default> defaults = Map.of();

    ModdedPermissions(LoaderHooks hooks) {
        this.hooks = hooks;
    }

    void update(Collection<Permission> declared) {
        Map<String, Permission.Default> next = new HashMap<>();
        for (Permission permission : declared) {
            next.putIfAbsent(permission.node(), permission.fallback());
        }
        defaults = Map.copyOf(next);
    }

    boolean check(CommandSourceStack source, String node) {
        return hooks.hasPermission(source, node, fallback(node));
    }

    boolean check(ServerPlayer player, String node) {
        return hooks.hasPermission(player, node, fallback(node));
    }

    private Permission.Default fallback(String node) {
        return defaults.getOrDefault(node, Permission.Default.OPERATORS);
    }
}
