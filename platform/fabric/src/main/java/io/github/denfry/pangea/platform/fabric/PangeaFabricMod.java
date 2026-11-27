package io.github.denfry.pangea.platform.fabric;

import io.github.denfry.pangea.platform.modded.ModdedRuntime;
import net.fabricmc.api.DedicatedServerModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;

/** The Pangea runtime as a Fabric server mod: Fabric API events wired to the shared modded runtime. */
public final class PangeaFabricMod implements DedicatedServerModInitializer {

    private final ModdedRuntime runtime = new ModdedRuntime(new FabricHooks());

    @Override
    public void onInitializeServer() {
        // Plugins enable once worlds are loaded, matching Paper's default plugin load order.
        ServerLifecycleEvents.SERVER_STARTED.register(runtime::start);
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> runtime.stop());
        ServerTickEvents.END_SERVER_TICK.register(server -> runtime.tick());
        // Rebuilt dispatchers (/reload) get every known Pangea command again.
        CommandRegistrationCallback.EVENT.register((dispatcher, registries, environment) ->
                runtime.addCommands(dispatcher));
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
                runtime.playerJoined(handler.getPlayer()));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                runtime.playerLeft(handler.getPlayer()));
    }
}
