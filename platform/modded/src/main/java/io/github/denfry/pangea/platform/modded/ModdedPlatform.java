package io.github.denfry.pangea.platform.modded;

import io.github.denfry.pangea.api.Environment;
import io.github.denfry.pangea.api.PlatformInfo;
import io.github.denfry.pangea.api.PluginLogger;
import io.github.denfry.pangea.runtime.Platform;
import java.nio.file.Path;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

final class ModdedPlatform implements Platform {

    private final MinecraftServer server;
    private final PlatformInfo info;
    private final ModdedScheduler scheduler;

    private final boolean prefixLogLines;

    ModdedPlatform(MinecraftServer server, LoaderHooks hooks) {
        this.server = server;
        this.info = new PlatformInfo(hooks.platformName(), Environment.SERVER, server.getServerVersion(), false);
        this.prefixLogLines = hooks.prefixLogLines();
        this.scheduler = new ModdedScheduler(server);
    }

    @Override
    public PlatformInfo info() {
        return info;
    }

    @Override
    public PluginLogger logger(String name) {
        Logger logger = LoggerFactory.getLogger("pangea".equals(name) ? "Pangea" : "Pangea/" + name);
        // Some loaders' console formats omit logger names; then the prefix carries the attribution.
        String prefix = !prefixLogLines ? "" : "pangea".equals(name) ? "[Pangea] " : "[Pangea] [" + name + "] ";
        return new PluginLogger() {
            @Override
            public void info(String message) {
                logger.info(prefix + message);
            }

            @Override
            public void warn(String message) {
                logger.warn(prefix + message);
            }

            @Override
            public void error(String message, Throwable cause) {
                logger.error(prefix + message, cause);
            }
        };
    }

    @Override
    public ModdedScheduler scheduler() {
        return scheduler;
    }

    @Override
    public Path serverDirectory() {
        return server.getServerDirectory().toAbsolutePath();
    }

    @Override
    public void commandsChanged() {
        server.execute(() -> {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                server.getCommands().sendCommands(player);
            }
        });
    }
}
