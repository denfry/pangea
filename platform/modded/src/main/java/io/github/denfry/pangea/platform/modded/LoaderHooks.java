package io.github.denfry.pangea.platform.modded;

import io.github.denfry.pangea.api.command.Permission;
import java.util.Map;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

/**
 * What differs between mod loaders: permission providers, where player data lives, and how logs
 * look. Everything else in the modded runtimes is vanilla Minecraft and shared.
 */
public interface LoaderHooks {

    /** Platform name reported to plugins, for example {@code fabric}. */
    String platformName();

    /**
     * Whether plugin log lines need a {@code [Pangea] [plugin]} prefix because the loader's console
     * format leaves out logger names.
     */
    boolean prefixLogLines();

    /**
     * Asks the loader's permission system. {@code fallback} is the node's declared default, for
     * when no provider has an opinion.
     */
    boolean hasPermission(CommandSourceStack source, String node, Permission.Default fallback);

    /** Same as {@link #hasPermission(CommandSourceStack, String, Permission.Default)} for a player. */
    boolean hasPermission(ServerPlayer player, String node, Permission.Default fallback);

    /**
     * All Pangea values of a player, keyed by data key id; values are {@code DataCodec} JSON.
     * Empty when the player has none.
     */
    Map<String, String> readData(ServerPlayer player);

    /** Replaces all Pangea values of a player; an empty map removes the stored data. */
    void writeData(ServerPlayer player, Map<String, String> values);

    /**
     * The namespaced form loaders use: node {@code homes.use} becomes {@code homes:use}. Pangea
     * nodes always have a plugin id before the first dot.
     */
    static Identifier permissionId(String node) {
        int dot = node.indexOf('.');
        if (dot <= 0 || dot == node.length() - 1) {
            throw new IllegalArgumentException("Permission node needs at least two parts: " + node);
        }
        return Identifier.fromNamespaceAndPath(node.substring(0, dot), node.substring(dot + 1));
    }
}
