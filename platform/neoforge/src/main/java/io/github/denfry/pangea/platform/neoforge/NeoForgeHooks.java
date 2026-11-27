package io.github.denfry.pangea.platform.neoforge;

import com.mojang.serialization.Codec;
import io.github.denfry.pangea.api.command.Permission;
import io.github.denfry.pangea.platform.modded.LoaderHooks;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.server.permissions.Permissions;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.server.permission.PermissionAPI;
import net.neoforged.neoforge.server.permission.nodes.PermissionNode;
import net.neoforged.neoforge.server.permission.nodes.PermissionTypes;

/**
 * NeoForge's side of the modded runtime.
 *
 * <p>Permissions go through NeoForge's {@link PermissionAPI}, so LuckPerms and other handlers
 * answer them. NeoForge only accepts nodes registered while it gathers them at server start;
 * a node a plugin declares later falls back to its default until the next restart. The API covers
 * players only: the console and command blocks get the declared default against their vanilla
 * permission level, as on the other platforms.
 *
 * <p>Player data lives in one serialized, copy-on-death attachment.
 */
final class NeoForgeHooks implements LoaderHooks {

    private final Supplier<AttachmentType<Map<String, String>>> data;
    /** Nodes handed to NeoForge in the last gathering, by Pangea node name. */
    private volatile Map<String, PermissionNode<Boolean>> nodes = Map.of();

    NeoForgeHooks(Supplier<AttachmentType<Map<String, String>>> data) {
        this.data = data;
    }

    static AttachmentType<Map<String, String>> dataAttachment() {
        return AttachmentType.<Map<String, String>>builder(() -> Map.of())
                .serialize(Codec.unboundedMap(Codec.STRING, Codec.STRING).fieldOf("values"), values -> !values.isEmpty())
                .copyOnDeath()
                .build();
    }

    /** Builds NeoForge nodes for the given Pangea permissions and remembers them for checks. */
    List<PermissionNode<?>> nodesFor(Collection<Permission> declared) {
        Map<String, PermissionNode<Boolean>> next = new HashMap<>();
        for (Permission permission : declared) {
            Permission.Default fallback = permission.fallback();
            next.putIfAbsent(permission.node(), new PermissionNode<>(LoaderHooks.permissionId(permission.node()),
                    PermissionTypes.BOOLEAN,
                    (player, uuid, context) -> player != null
                            ? byLevel(player.permissions(), fallback)
                            : fallback == Permission.Default.EVERYONE));
        }
        nodes = Map.copyOf(next);
        return List.copyOf(next.values());
    }

    @Override
    public String platformName() {
        return "neoforge";
    }

    @Override
    public boolean prefixLogLines() {
        // NeoForge's console format shows logger names, which already name the plugin.
        return false;
    }

    @Override
    public boolean hasPermission(CommandSourceStack source, String node, Permission.Default fallback) {
        ServerPlayer player = source.getPlayer();
        return player != null ? hasPermission(player, node, fallback) : byLevel(source.permissions(), fallback);
    }

    @Override
    public boolean hasPermission(ServerPlayer player, String node, Permission.Default fallback) {
        PermissionNode<Boolean> registered = nodes.get(node);
        if (registered == null || !PermissionAPI.getRegisteredNodes().contains(registered)) {
            return byLevel(player.permissions(), fallback);
        }
        return PermissionAPI.getPermission(player, registered);
    }

    /** "Operators" means vanilla permission level 2, as on the other platforms. */
    private static boolean byLevel(PermissionSet permissions, Permission.Default fallback) {
        return switch (fallback) {
            case EVERYONE -> true;
            case NOBODY -> false;
            case OPERATORS -> permissions.hasPermission(Permissions.COMMANDS_GAMEMASTER);
        };
    }

    @Override
    public Map<String, String> readData(ServerPlayer player) {
        Map<String, String> values = player.getExistingDataOrNull(data.get());
        return values == null ? Map.of() : values;
    }

    @Override
    public void writeData(ServerPlayer player, Map<String, String> values) {
        if (values.isEmpty()) {
            player.removeData(data.get());
        } else {
            player.setData(data.get(), values);
        }
    }
}
