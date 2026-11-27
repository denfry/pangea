package io.github.denfry.pangea.platform.fabric;

import com.mojang.serialization.Codec;
import io.github.denfry.pangea.api.command.Permission;
import io.github.denfry.pangea.platform.modded.LoaderHooks;
import java.util.Map;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.permission.v1.PermissionContextOwner;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionLevel;

/**
 * Fabric's side of the modded runtime. Permissions go through Fabric's permission API, so LuckPerms
 * and other providers answer them; without a provider the node's declared default applies, and
 * "operators" means vanilla permission level 2. Player data lives in one persistent, copy-on-death
 * attachment.
 */
final class FabricHooks implements LoaderHooks {

    /** All Pangea data of a player, keyed by data key id; values are DataCodec JSON. */
    static final AttachmentType<Map<String, String>> DATA = AttachmentRegistry.create(
            Identifier.fromNamespaceAndPath("pangea", "data"),
            builder -> builder.persistent(Codec.unboundedMap(Codec.STRING, Codec.STRING)).copyOnDeath());

    @Override
    public String platformName() {
        return "fabric";
    }

    @Override
    public boolean prefixLogLines() {
        // The default Fabric console format omits logger names.
        return true;
    }

    @Override
    public boolean hasPermission(CommandSourceStack source, String node, Permission.Default fallback) {
        return check(source, node, fallback);
    }

    @Override
    public boolean hasPermission(ServerPlayer player, String node, Permission.Default fallback) {
        return check(player, node, fallback);
    }

    private static boolean check(PermissionContextOwner owner, String node, Permission.Default fallback) {
        Identifier id = LoaderHooks.permissionId(node);
        return switch (fallback) {
            case EVERYONE -> owner.checkPermission(id, true);
            case NOBODY -> owner.checkPermission(id, false);
            case OPERATORS -> owner.checkPermission(id, PermissionLevel.GAMEMASTERS);
        };
    }

    @Override
    public Map<String, String> readData(ServerPlayer player) {
        return player.getAttachedOrElse(DATA, Map.of());
    }

    @Override
    public void writeData(ServerPlayer player, Map<String, String> values) {
        if (values.isEmpty()) {
            player.removeAttached(DATA);
        } else {
            player.setAttached(DATA, values);
        }
    }
}
