package io.github.denfry.pangea.examples.homes;

import static io.github.denfry.pangea.api.command.CommandNode.literal;

import io.github.denfry.pangea.api.PangeaPlugin;
import io.github.denfry.pangea.api.PluginContext;
import io.github.denfry.pangea.api.command.CommandContext;
import io.github.denfry.pangea.api.command.CommandException;
import io.github.denfry.pangea.api.command.CommandSource;
import io.github.denfry.pangea.api.command.Permission;
import io.github.denfry.pangea.api.proxy.ProxyJoinEvent;
import io.github.denfry.pangea.api.proxy.ProxyPlayer;
import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.ConcurrentHashMap;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

/**
 * The proxy side of homes. {@code /network-homes set} remembers which backend server the player is
 * on; {@code /network-homes} sends them back there from anywhere on the network. Stored in the
 * plugin's data directory, since a proxy has no player data of its own.
 */
public final class NetworkHomes implements PangeaPlugin {

    private final Map<String, String> homeServers = new ConcurrentHashMap<>();
    private Path file;

    @Override
    public void enable(PluginContext context) throws IOException {
        file = context.dataDirectory().resolve("network-homes.properties");
        load();
        Permission use = Permission.everyone("homes.network");

        context.commands().register(literal("network-homes")
                .description("Go to your network home server")
                .permission(use)
                .executes(this::goHome)
                .then(literal("set").executes(this::setHome)));

        context.events().on(ProxyJoinEvent.class, event -> {
            String server = homeServers.get(event.player().uuid().toString());
            event.player().sendMessage(server == null
                    ? Component.text("No network home yet. /network-homes set saves the server you are on.",
                            NamedTextColor.GRAY)
                    : Component.text("Your network home is " + server + ". /network-homes takes you there.",
                            NamedTextColor.GRAY));
        });
        context.logger().info("Network homes ready on " + context.platform().name());
    }

    private void setHome(CommandContext ctx) throws CommandException {
        ProxyPlayer player = player(ctx.source());
        String server = player.currentServer().orElseThrow(() ->
                new CommandException(Component.text("You are not on a server yet.", NamedTextColor.RED)));
        homeServers.put(player.uuid().toString(), server);
        save();
        player.sendMessage(Component.text("Network home set to " + server + ".", NamedTextColor.GREEN));
    }

    private void goHome(CommandContext ctx) throws CommandException {
        ProxyPlayer player = player(ctx.source());
        String server = homeServers.get(player.uuid().toString());
        if (server == null) {
            throw new CommandException(Component.text(
                    "No network home yet. /network-homes set saves the server you are on.", NamedTextColor.RED));
        }
        if (player.currentServer().filter(server::equals).isPresent()) {
            player.sendMessage(Component.text("You are already on your network home " + server + ".",
                    NamedTextColor.YELLOW));
            return;
        }
        player.connect(server).thenAccept(arrived -> player.sendMessage(arrived
                ? Component.text("Welcome to your network home " + server + ".", NamedTextColor.GREEN)
                : Component.text("Could not connect to " + server + ".", NamedTextColor.RED)));
    }

    private void load() throws IOException {
        if (!Files.exists(file)) {
            return;
        }
        Properties properties = new Properties();
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            properties.load(reader);
        }
        properties.forEach((uuid, server) -> homeServers.put(uuid.toString(), server.toString()));
    }

    /** Writes a complete new file and moves it into place, so a crash never leaves half a file. */
    private synchronized void save() {
        Properties properties = new Properties();
        properties.putAll(homeServers);
        Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
        try {
            try (Writer writer = Files.newBufferedWriter(temporary, StandardCharsets.UTF_8)) {
                properties.store(writer, "Network home server per player UUID");
            }
            Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot save " + file, e);
        }
    }

    private static ProxyPlayer player(CommandSource source) throws CommandException {
        return source.proxyPlayer().orElseThrow(() ->
                new CommandException(Component.text("Only players have network homes.", NamedTextColor.RED)));
    }
}
