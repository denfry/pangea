package io.github.denfry.pangea.platform.paper;

import io.github.denfry.pangea.api.command.CommandSource;
import io.github.denfry.pangea.api.command.Permission;
import io.github.denfry.pangea.api.world.ServerPlayer;
import io.github.denfry.pangea.runtime.command.BrigadierCompiler;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.Optional;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.audience.ForwardingAudience;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

final class PaperSourceBridge implements BrigadierCompiler.SourceBridge<CommandSourceStack> {

    private final PaperPlayers players;

    PaperSourceBridge(PaperPlayers players) {
        this.players = players;
    }

    @Override
    public CommandSource wrap(CommandSourceStack source) {
        CommandSender sender = source.getSender();
        Optional<ServerPlayer> player = sender instanceof Player p ? Optional.of(players.get(p)) : Optional.empty();
        return new Source(sender, player);
    }

    @Override
    public boolean hasPermission(CommandSourceStack source, Permission permission) {
        // Defaults come from the Bukkit permission registered for the node (see PangeaPaperPlugin).
        return source.getSender().hasPermission(permission.node());
    }

    private record Source(CommandSender sender, Optional<ServerPlayer> player)
            implements CommandSource, ForwardingAudience.Single {

        @Override
        public Audience audience() {
            return sender;
        }

        @Override
        public boolean hasPermission(String node) {
            return sender.hasPermission(node);
        }
    }
}
