package io.github.denfry.pangea.platform.modded;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.LiteralCommandNode;
import io.github.denfry.pangea.api.command.Permission;
import io.github.denfry.pangea.runtime.PangeaRuntime;
import io.github.denfry.pangea.runtime.command.BrigadierCompiler;
import io.github.denfry.pangea.runtime.command.CommandRegistry;
import io.github.denfry.pangea.runtime.event.PlayerEvents;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The Pangea runtime on a mod loader. The loader's entry point calls these methods from its own
 * events, all on the server thread; everything behind them is vanilla Minecraft.
 */
public final class ModdedRuntime {

    private static final Logger LOG = LoggerFactory.getLogger("Pangea");

    private final LoaderHooks hooks;
    /** Nodes Pangea added, by identity, to tell them apart from vanilla and other mods' commands. */
    private final Set<CommandNode<CommandSourceStack>> ownNodes = Collections.newSetFromMap(new IdentityHashMap<>());
    private PangeaRuntime runtime;
    private ModdedPlatform platform;
    private ModdedPlayers players;
    private BrigadierCompiler<CommandSourceStack> compiler;

    public ModdedRuntime(LoaderHooks hooks) {
        this.hooks = hooks;
    }

    public boolean isRunning() {
        return runtime != null;
    }

    /** Loads and enables plugins. Call once worlds are loaded; later calls do nothing. */
    public void start(MinecraftServer server) {
        if (runtime != null) {
            return;
        }
        ModdedPermissions permissions = new ModdedPermissions(hooks);
        players = new ModdedPlayers(server, hooks, permissions);
        platform = new ModdedPlatform(server, hooks);
        runtime = new PangeaRuntime(platform);
        compiler = new BrigadierCompiler<>(new ModdedSourceBridge(players, permissions), runtime::isEnabled,
                runtime.errors());
        runtime.commands().onChange(() -> {
            permissions.update(runtime.commands().permissions());
            addCommands(server.getCommands().getDispatcher());
        });
        permissions.update(runtime.commands().permissions());
        addCommands(server.getCommands().getDispatcher());
        runtime.start();
    }

    /** Disables plugins in reverse order and stops Pangea's scheduler. */
    public void stop() {
        if (runtime != null) {
            runtime.stop();
            platform.scheduler().shutdown();
            runtime = null;
        }
    }

    /** Runs due tasks; call at the end of every server tick. */
    public void tick() {
        if (runtime != null) {
            platform.scheduler().tick();
        }
    }

    /** Every permission plugins have declared through their commands so far. */
    public Collection<Permission> declaredPermissions() {
        return runtime == null ? List.of() : runtime.commands().permissions();
    }

    public void playerJoined(ServerPlayer player) {
        if (runtime != null) {
            runtime.events().post(new PlayerEvents.Join(players.get(player)));
        }
    }

    public void playerLeft(ServerPlayer player) {
        if (runtime != null) {
            runtime.events().post(new PlayerEvents.Quit(players.get(player)));
            players.remove(player.getUUID());
        }
    }

    /**
     * Adds Pangea commands that are not in the dispatcher yet; call again for a rebuilt dispatcher
     * ({@code /reload}). A name taken by vanilla or another mod is left alone: Brigadier would merge
     * the two trees otherwise.
     */
    public void addCommands(CommandDispatcher<CommandSourceStack> dispatcher) {
        if (runtime == null) {
            return;
        }
        for (CommandRegistry.Registered registered : runtime.commands().all()) {
            String name = registered.node().name();
            CommandNode<CommandSourceStack> existing = dispatcher.getRoot().getChild(name);
            if (existing == null) {
                LiteralCommandNode<CommandSourceStack> node = compiler.compile(registered);
                dispatcher.getRoot().addChild(node);
                ownNodes.add(node);
            } else if (!ownNodes.contains(existing)) {
                LOG.warn("Command /{} of Pangea plugin '{}' is not registered: the name is already taken", name,
                        registered.pluginId());
            }
        }
    }
}
