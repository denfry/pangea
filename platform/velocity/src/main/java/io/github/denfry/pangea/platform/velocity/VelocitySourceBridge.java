package io.github.denfry.pangea.platform.velocity;

import com.velocitypowered.api.command.CommandSource;
import com.velocitypowered.api.proxy.Player;
import io.github.denfry.pangea.api.command.Permission;
import io.github.denfry.pangea.runtime.command.BrigadierCompiler;
import java.util.Optional;
import java.util.function.Function;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.audience.ForwardingAudience;

final class VelocitySourceBridge implements BrigadierCompiler.SourceBridge<CommandSource> {

    private final Function<Player, VelocityProxyPlayer> players;
    private final VelocityPermissions permissions;

    VelocitySourceBridge(Function<Player, VelocityProxyPlayer> players, VelocityPermissions permissions) {
        this.players = players;
        this.permissions = permissions;
    }

    @Override
    public io.github.denfry.pangea.api.command.CommandSource wrap(CommandSource source) {
        Optional<io.github.denfry.pangea.api.Player> player =
                source instanceof Player p ? Optional.of(players.apply(p)) : Optional.empty();
        return new Source(source, player, permissions);
    }

    @Override
    public boolean hasPermission(CommandSource source, Permission permission) {
        return permissions.check(source, permission.node());
    }

    /** Velocity's command sources are audiences already. */
    private record Source(CommandSource source, Optional<io.github.denfry.pangea.api.Player> player,
            VelocityPermissions permissions)
            implements io.github.denfry.pangea.api.command.CommandSource, ForwardingAudience.Single {

        @Override
        public Audience audience() {
            return source;
        }

        @Override
        public boolean hasPermission(String node) {
            return permissions.check(source, node);
        }
    }
}
