package io.github.denfry.pangea.platform.fabric;

import io.github.denfry.pangea.api.command.CommandSource;
import io.github.denfry.pangea.api.command.Permission;
import io.github.denfry.pangea.api.world.ServerPlayer;
import io.github.denfry.pangea.runtime.command.BrigadierCompiler;
import java.util.Optional;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.audience.ForwardingAudience;
import net.minecraft.commands.CommandSourceStack;

final class FabricSourceBridge implements BrigadierCompiler.SourceBridge<CommandSourceStack> {

    private final FabricPlayers players;
    private final FabricPermissions permissions;

    FabricSourceBridge(FabricPlayers players, FabricPermissions permissions) {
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

    /** adventure-platform-fabric makes {@link CommandSourceStack} a forwarding audience. */
    private record Source(CommandSourceStack stack, Optional<ServerPlayer> player, FabricPermissions permissions)
            implements CommandSource, ForwardingAudience.Single {

        @Override
        public Audience audience() {
            return stack;
        }

        @Override
        public boolean hasPermission(String node) {
            return permissions.check(stack, node);
        }
    }
}
