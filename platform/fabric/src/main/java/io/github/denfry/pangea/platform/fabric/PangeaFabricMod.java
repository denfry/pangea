package io.github.denfry.pangea.platform.fabric;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.LiteralCommandNode;
import com.mojang.serialization.Codec;
import io.github.denfry.pangea.runtime.PangeaRuntime;
import io.github.denfry.pangea.runtime.command.BrigadierCompiler;
import io.github.denfry.pangea.runtime.command.CommandRegistry;
import io.github.denfry.pangea.runtime.event.PlayerEvents;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import net.fabricmc.api.DedicatedServerModInitializer;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** The Pangea runtime as a Fabric server mod. */
public final class PangeaFabricMod implements DedicatedServerModInitializer {

    static final Logger LOG = LoggerFactory.getLogger("Pangea");

    /** All Pangea data of a player, keyed by data key id; values are DataCodec JSON. */
    static final AttachmentType<Map<String, String>> DATA = AttachmentRegistry.create(
            Identifier.fromNamespaceAndPath("pangea", "data"),
            builder -> builder.persistent(Codec.unboundedMap(Codec.STRING, Codec.STRING)).copyOnDeath());

    private PangeaRuntime runtime;
    private FabricPlatform platform;
    private FabricPlayers players;
    private BrigadierCompiler<CommandSourceStack> compiler;
    /** Nodes Pangea added, by identity, to tell them apart from vanilla and other mods' commands. */
    private final Set<CommandNode<CommandSourceStack>> ownNodes = Collections.newSetFromMap(new IdentityHashMap<>());

    @Override
    public void onInitializeServer() {
        // Plugins enable once worlds are loaded, matching Paper's default plugin load order.
        ServerLifecycleEvents.SERVER_STARTED.register(this::start);
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> stop());
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (platform != null) {
                platform.scheduler().tick();
            }
        });
        // Rebuilt dispatchers (/reload) get every known Pangea command again.
        CommandRegistrationCallback.EVENT.register((dispatcher, registries, environment) -> {
            if (runtime != null) {
                addCommands(dispatcher);
            }
        });
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            if (runtime != null) {
                runtime.events().post(new PlayerEvents.Join(players.get(handler.getPlayer())));
            }
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            if (runtime != null) {
                runtime.events().post(new PlayerEvents.Quit(players.get(handler.getPlayer())));
                players.remove(handler.getPlayer().getUUID());
            }
        });
    }

    private void start(MinecraftServer server) {
        players = new FabricPlayers(server);
        FabricPermissions permissions = new FabricPermissions();
        platform = new FabricPlatform(server);
        runtime = new PangeaRuntime(platform);
        compiler = new BrigadierCompiler<>(new FabricSourceBridge(players, permissions), runtime::isEnabled,
                runtime.errors());
        players.permissions(permissions);
        runtime.commands().onChange(() -> {
            permissions.update(runtime.commands().permissions());
            addCommands(server.getCommands().getDispatcher());
        });
        permissions.update(runtime.commands().permissions());
        addCommands(server.getCommands().getDispatcher());
        runtime.start();
    }

    private void stop() {
        if (runtime != null) {
            runtime.stop();
            platform.scheduler().shutdown();
        }
    }

    /**
     * Adds Pangea commands that are not in the dispatcher yet. A name taken by vanilla or another mod
     * is left alone: Brigadier would merge the two trees otherwise.
     */
    private void addCommands(CommandDispatcher<CommandSourceStack> dispatcher) {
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
