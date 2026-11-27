package io.github.denfry.pangea.platform.velocity;

import com.google.inject.Inject;
import com.mojang.brigadier.tree.LiteralCommandNode;
import com.velocitypowered.api.command.BrigadierCommand;
import com.velocitypowered.api.command.CommandManager;
import com.velocitypowered.api.command.CommandSource;
import com.velocitypowered.api.event.Subscribe;
import com.velocitypowered.api.event.connection.DisconnectEvent;
import com.velocitypowered.api.event.player.ServerPostConnectEvent;
import com.velocitypowered.api.event.proxy.ProxyInitializeEvent;
import com.velocitypowered.api.event.proxy.ProxyShutdownEvent;
import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.proxy.ProxyServer;
import io.github.denfry.pangea.runtime.PangeaRuntime;
import io.github.denfry.pangea.runtime.command.BrigadierCompiler;
import io.github.denfry.pangea.runtime.command.CommandRegistry;
import io.github.denfry.pangea.runtime.event.PlayerEvents;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** The Pangea runtime as a Velocity plugin. Loads the {@code proxy} entrypoints of Pangea plugins. */
public final class PangeaVelocityPlugin {

    private static final Logger LOG = LoggerFactory.getLogger("pangea");

    private final ProxyServer proxy;
    private final VelocityPermissions permissions = new VelocityPermissions();
    private final Map<UUID, VelocityProxyPlayer> players = new ConcurrentHashMap<>();
    private final Set<String> registeredCommands = ConcurrentHashMap.newKeySet();
    private PangeaRuntime runtime;
    private BrigadierCompiler<CommandSource> compiler;

    @Inject
    public PangeaVelocityPlugin(ProxyServer proxy) {
        this.proxy = proxy;
    }

    @Subscribe
    public void onInitialize(ProxyInitializeEvent event) {
        runtime = new PangeaRuntime(new VelocityPlatform(new VelocityScheduler(proxy, this)));
        compiler = new BrigadierCompiler<>(new VelocitySourceBridge(this::player, permissions), runtime::isEnabled,
                runtime.errors());
        runtime.commands().onChange(this::commandsChanged);
        commandsChanged();
        runtime.start();
    }

    @Subscribe
    public void onShutdown(ProxyShutdownEvent event) {
        if (runtime != null) {
            runtime.stop();
        }
    }

    /** The first backend connection completes a join: messages reach the player from then on. */
    @Subscribe
    public void onServerConnected(ServerPostConnectEvent event) {
        if (runtime != null && event.getPreviousServer() == null) {
            runtime.events().post(new PlayerEvents.ProxyJoin(player(event.getPlayer())));
        }
    }

    @Subscribe
    public void onDisconnect(DisconnectEvent event) {
        players.remove(event.getPlayer().getUniqueId());
    }

    private VelocityProxyPlayer player(Player player) {
        return players.computeIfAbsent(player.getUniqueId(), id -> new VelocityProxyPlayer(proxy, player, permissions));
    }

    /**
     * Registers Pangea commands Velocity does not have yet. A name another Velocity plugin already
     * uses is left alone, as on the other platforms.
     */
    private synchronized void commandsChanged() {
        permissions.update(runtime.commands().permissions());
        CommandManager manager = proxy.getCommandManager();
        for (CommandRegistry.Registered registered : runtime.commands().all()) {
            String name = registered.node().name();
            if (registeredCommands.contains(name)) {
                continue;
            }
            if (manager.hasCommand(name)) {
                LOG.warn("Command /{} of Pangea plugin '{}' is not registered: the name is already taken", name,
                        registered.pluginId());
                continue;
            }
            LiteralCommandNode<CommandSource> node = compiler.compile(registered);
            BrigadierCommand command = new BrigadierCommand(node);
            manager.register(manager.metaBuilder(command).plugin(this).build(), command);
            registeredCommands.add(name);
        }
    }
}
