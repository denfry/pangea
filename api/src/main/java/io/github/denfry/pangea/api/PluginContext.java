package io.github.denfry.pangea.api;

import io.github.denfry.pangea.api.command.Commands;
import io.github.denfry.pangea.api.data.DataKey;
import io.github.denfry.pangea.api.data.DataType;
import io.github.denfry.pangea.api.event.Events;
import io.github.denfry.pangea.api.scheduler.Scheduler;
import java.nio.file.Path;

/** A plugin's view of the Pangea runtime. One instance per plugin; safe to use from any thread. */
public interface PluginContext {

    /** The plugin id from {@code pangea-plugin.json}. */
    String id();

    /** The plugin version from {@code pangea-plugin.json}. */
    String version();

    /** A logger whose lines are prefixed with the plugin id. */
    PluginLogger logger();

    /** This plugin's own data directory ({@code pangea/data/<id>}); created on first access. */
    Path dataDirectory();

    /** Information about the platform the runtime is running on. */
    PlatformInfo platform();

    Scheduler scheduler();

    Commands commands();

    Events events();

    /**
     * Creates a persistent data key owned by this plugin. Keys of different plugins never collide,
     * even when they share a name.
     *
     * @param name lowercase name, {@code [a-z0-9_.-]+}
     */
    <T> DataKey<T> dataKey(String name, DataType<T> type);
}
