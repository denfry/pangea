package io.github.denfry.pangea.platform.velocity;

import com.velocitypowered.api.network.ProtocolVersion;
import io.github.denfry.pangea.api.Environment;
import io.github.denfry.pangea.api.PlatformInfo;
import io.github.denfry.pangea.api.PluginLogger;
import io.github.denfry.pangea.runtime.Platform;
import java.nio.file.Path;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

final class VelocityPlatform implements Platform {

    private final PlatformInfo info = new PlatformInfo("velocity", Environment.PROXY,
            ProtocolVersion.MAXIMUM_VERSION.getMostRecentSupportedVersion(), false);
    private final VelocityScheduler scheduler;

    VelocityPlatform(VelocityScheduler scheduler) {
        this.scheduler = scheduler;
    }

    @Override
    public PlatformInfo info() {
        return info;
    }

    @Override
    public PluginLogger logger(String name) {
        // Velocity's console format shows logger names, which name the plugin.
        Logger logger = LoggerFactory.getLogger("pangea".equals(name) ? "pangea" : "pangea/" + name);
        return new PluginLogger() {
            @Override
            public void info(String message) {
                logger.info(message);
            }

            @Override
            public void warn(String message) {
                logger.warn(message);
            }

            @Override
            public void error(String message, Throwable cause) {
                logger.error(message, cause);
            }
        };
    }

    @Override
    public VelocityScheduler scheduler() {
        return scheduler;
    }

    @Override
    public Path serverDirectory() {
        return Path.of("").toAbsolutePath();
    }

    @Override
    public void commandsChanged() {
        // Velocity merges its commands into the tree each backend sends, so players get new proxy
        // commands with the next tree (the next server switch); there is no call to resend it.
    }
}
