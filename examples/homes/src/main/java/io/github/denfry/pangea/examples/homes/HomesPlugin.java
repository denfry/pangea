package io.github.denfry.pangea.examples.homes;

import static io.github.denfry.pangea.api.command.CommandNode.argument;
import static io.github.denfry.pangea.api.command.CommandNode.literal;

import io.github.denfry.pangea.api.PangeaPlugin;
import io.github.denfry.pangea.api.PluginContext;
import io.github.denfry.pangea.api.command.ArgumentType;
import io.github.denfry.pangea.api.command.CommandContext;
import io.github.denfry.pangea.api.command.CommandException;
import io.github.denfry.pangea.api.command.CommandSource;
import io.github.denfry.pangea.api.command.Permission;
import io.github.denfry.pangea.api.data.DataKey;
import io.github.denfry.pangea.api.data.DataType;
import io.github.denfry.pangea.api.event.PlayerJoinEvent;
import io.github.denfry.pangea.api.world.Location;
import io.github.denfry.pangea.api.world.ServerPlayer;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

/** {@code /sethome}, {@code /home}, {@code /delhome} and {@code /homes}, stored on the player. */
public final class HomesPlugin implements PangeaPlugin {

    static final int MAX_HOMES = 10;

    private DataKey<Map<String, Location>> homesKey;

    @Override
    public void enable(PluginContext context) {
        homesKey = context.dataKey("homes", DataType.mapOf(DataType.location()));
        Permission use = Permission.everyone("homes.use");

        context.commands().register(literal("sethome")
                .description("Save where you stand as a home")
                .permission(use)
                .then(argument("name", ArgumentType.word()).executes(this::setHome)));

        context.commands().register(literal("home")
                .description("Teleport to one of your homes")
                .permission(use)
                .then(argument("name", ArgumentType.word())
                        .suggests(this::homeNames)
                        .executes(this::teleportHome)));

        context.commands().register(literal("delhome")
                .description("Delete one of your homes")
                .permission(use)
                .then(argument("name", ArgumentType.word())
                        .suggests(this::homeNames)
                        .executes(this::deleteHome)));

        context.commands().register(literal("homes")
                .description("List your homes")
                .permission(use)
                .executes(this::listHomes));

        context.events().on(PlayerJoinEvent.class, event -> {
            int count = homes(event.player()).size();
            if (count > 0) {
                event.player().sendMessage(Component.text(
                        "You have " + count + " home(s). /homes lists them.", NamedTextColor.GRAY));
            }
        });
        context.logger().info("Homes ready on " + context.platform().name());
    }

    private void setHome(CommandContext ctx) throws CommandException {
        ServerPlayer player = player(ctx.source());
        String name = ctx.argument("name", String.class);
        Map<String, Location> homes = new LinkedHashMap<>(homes(player));
        if (!homes.containsKey(name) && homes.size() >= MAX_HOMES) {
            throw new CommandException(Component.text("You already have " + MAX_HOMES + " homes.", NamedTextColor.RED));
        }
        homes.put(name, player.location());
        player.data().set(homesKey, homes);
        player.sendMessage(Component.text("Home '" + name + "' set.", NamedTextColor.GREEN));
    }

    private void teleportHome(CommandContext ctx) throws CommandException {
        ServerPlayer player = player(ctx.source());
        String name = ctx.argument("name", String.class);
        Location target = homes(player).get(name);
        if (target == null) {
            throw new CommandException(Component.text("No home called '" + name + "'.", NamedTextColor.RED));
        }
        player.teleport(target).thenAccept(arrived -> player.sendMessage(arrived
                ? Component.text("Welcome home.", NamedTextColor.GREEN)
                : Component.text("Could not teleport to '" + name + "'.", NamedTextColor.RED)));
    }

    private void deleteHome(CommandContext ctx) throws CommandException {
        ServerPlayer player = player(ctx.source());
        String name = ctx.argument("name", String.class);
        Map<String, Location> homes = new LinkedHashMap<>(homes(player));
        if (homes.remove(name) == null) {
            throw new CommandException(Component.text("No home called '" + name + "'.", NamedTextColor.RED));
        }
        if (homes.isEmpty()) {
            player.data().remove(homesKey);
        } else {
            player.data().set(homesKey, homes);
        }
        player.sendMessage(Component.text("Home '" + name + "' deleted.", NamedTextColor.YELLOW));
    }

    private void listHomes(CommandContext ctx) throws CommandException {
        ServerPlayer player = player(ctx.source());
        Map<String, Location> homes = homes(player);
        if (homes.isEmpty()) {
            player.sendMessage(Component.text("No homes yet. /sethome <name> saves one.", NamedTextColor.GRAY));
            return;
        }
        player.sendMessage(Component.text("Homes: " + String.join(", ", homes.keySet()), NamedTextColor.AQUA));
    }

    private Collection<String> homeNames(CommandSource source) {
        return source.serverPlayer().<Collection<String>>map(p -> homes(p).keySet()).orElse(List.of());
    }

    private Map<String, Location> homes(ServerPlayer player) {
        return player.data().get(homesKey).orElse(Map.of());
    }

    private static ServerPlayer player(CommandSource source) throws CommandException {
        return source.serverPlayer().orElseThrow(() ->
                new CommandException(Component.text("Only players have homes.", NamedTextColor.RED)));
    }
}
