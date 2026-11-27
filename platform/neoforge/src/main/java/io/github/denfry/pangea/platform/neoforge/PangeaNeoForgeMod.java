package io.github.denfry.pangea.platform.neoforge;

import io.github.denfry.pangea.platform.modded.ModdedRuntime;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.neoforged.neoforge.server.permission.events.PermissionGatherEvent;

/** The Pangea runtime as a NeoForge server mod: NeoForge events wired to the shared modded runtime. */
@Mod(value = "pangea", dist = Dist.DEDICATED_SERVER)
public final class PangeaNeoForgeMod {

    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, "pangea");
    /** All Pangea data of a player, keyed by data key id; values are DataCodec JSON. */
    private static final Supplier<AttachmentType<Map<String, String>>> DATA =
            ATTACHMENTS.register("data", NeoForgeHooks::dataAttachment);

    private final NeoForgeHooks hooks = new NeoForgeHooks(DATA);
    private final ModdedRuntime runtime = new ModdedRuntime(hooks);
    private MinecraftServer server;

    public PangeaNeoForgeMod(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
        IEventBus bus = NeoForge.EVENT_BUS;
        bus.addListener((ServerAboutToStartEvent event) -> server = event.getServer());
        // NeoForge gathers permission nodes once, after worlds load and before the server has
        // started. Plugins declare theirs while enabling, so they enable here; otherwise no
        // permission handler (LuckPerms, ...) would ever see their nodes.
        bus.addListener((PermissionGatherEvent.Nodes event) -> {
            if (server != null) {
                runtime.start(server);
            }
            event.addNodes(hooks.nodesFor(runtime.declaredPermissions()));
        });
        // Fallback should NeoForge ever skip gathering: plugins still enable, with default permissions.
        bus.addListener((ServerStartedEvent event) -> runtime.start(event.getServer()));
        bus.addListener((ServerStoppingEvent event) -> runtime.stop());
        bus.addListener((ServerTickEvent.Post event) -> runtime.tick());
        // Rebuilt dispatchers (/reload) get every known Pangea command again.
        bus.addListener((RegisterCommandsEvent event) -> runtime.addCommands(event.getDispatcher()));
        bus.addListener((PlayerEvent.PlayerLoggedInEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                runtime.playerJoined(player);
            }
        });
        bus.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                runtime.playerLeft(player);
            }
        });
    }
}
