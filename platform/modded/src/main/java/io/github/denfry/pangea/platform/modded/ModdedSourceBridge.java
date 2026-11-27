package io.github.denfry.pangea.platform.modded;

import io.github.denfry.pangea.api.command.CommandSource;
import io.github.denfry.pangea.api.command.Permission;
import io.github.denfry.pangea.api.world.ServerPlayer;
import io.github.denfry.pangea.runtime.command.BrigadierCompiler;
import java.util.Optional;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.audience.ForwardingAudience;
import net.minecraft.commands.CommandSourceStack;

final class ModdedSourceBridge implements BrigadierCompiler.SourceBridge<CommandSourceStack> {

    private final ModdedPlayers players;
    private final ModdedPermissions permissions;

    ModdedSourceBridge(ModdedPlayers players, ModdedPermissions permissions) {
        this.players = players;
        this.permissions = permissions;
    }

    @Override
    public CommandSource wrap(CommandSourceStack source) {
        net.minecraft.server.level.ServerPlayer player = source.getPlayer();
        Optional<ServerPlayer> wrapped = player == null ? Optional.empty() : Optional.of(players.get(player));
        return new Source(source, wrapped, permissions);
    }

    @Override
    public boolean hasPermission(CommandSourceStack source, Permission permission) {
        return permissions.check(source, permission.node());
    }

    /**
     * adventure-platform-fabric and adventure-platform-neoforge make {@link CommandSourceStack} an
     * audience at runtime; this module compiles against plain vanilla classes, hence the cast.
     */
    private record Source(CommandSourceStack stack, Optional<ServerPlayer> player, ModdedPermissions permissions)
            implements CommandSource, ForwardingAudience.Single {

        @Override
        public Audience audience() {
            return (Audience) (Object) stack;
        }

        @Override
        public boolean hasPermission(String node) {
            return permissions.check(stack, node);
        }
    }
}
