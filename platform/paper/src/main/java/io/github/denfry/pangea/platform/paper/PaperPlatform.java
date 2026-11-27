package io.github.denfry.pangea.platform.paper;

import io.github.denfry.pangea.api.Environment;
import io.github.denfry.pangea.api.PlatformInfo;
import io.github.denfry.pangea.api.PluginLogger;
import io.github.denfry.pangea.api.scheduler.Scheduler;
import io.github.denfry.pangea.runtime.Platform;
import java.nio.file.Path;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

final class PaperPlatform implements Platform {

    private final JavaPlugin plugin;
    private final PlatformInfo info;
    private final PaperScheduler scheduler;

    PaperPlatform(JavaPlugin plugin) {
        this.plugin = plugin;
        boolean folia = isFolia();
        this.info = new PlatformInfo(folia ? "folia" : "paper", Environment.SERVER, plugin.getServer().getMinecraftVersion(), folia);
        this.scheduler = new PaperScheduler(plugin);
    }

    private static boolean isFolia() {
        try {
            Class.forName("io.papermc.paper.threadedregions.RegionizedServer");
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }

    @Override
    public PlatformInfo info() {
        return info;
    }

    @Override
    public PluginLogger logger(String name) {
        Logger logger = plugin.getLogger();
        String prefix = "pangea".equals(name) ? "" : "[" + name + "] ";
        return new PluginLogger() {
            @Override
            public void info(String message) {
                logger.info(prefix + message);
            }

            @Override
            public void warn(String message) {
                logger.warning(prefix + message);
            }

            @Override
            public void error(String message, Throwable cause) {
                logger.log(Level.SEVERE, prefix + message, cause);
            }
        };
    }

    @Override
    public Scheduler scheduler() {
        return scheduler;
    }

    @Override
    public Path serverDirectory() {
        return Path.of("").toAbsolutePath();
    }

    @Override
    public void commandsChanged() {
        // Each player's command tree is resent from that player's own context (Folia-safe).
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            player.getScheduler().run(plugin, task -> player.updateCommands(), null);
        }
    }
}
