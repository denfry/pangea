package io.github.denfry.pangea.runtime;

import io.github.denfry.pangea.api.PlatformInfo;
import io.github.denfry.pangea.api.PluginLogger;
import io.github.denfry.pangea.api.scheduler.Scheduler;
import java.nio.file.Path;

/** What a platform adapter provides to the runtime. */
public interface Platform {

    PlatformInfo info();

    /** A logger for the runtime ({@code "pangea"}) or for one plugin. */
    PluginLogger logger(String name);

    /** The platform's scheduler; the runtime wraps it per plugin. */
    Scheduler scheduler();

    /** The server's working directory; Pangea keeps its files in {@code pangea/} under it. */
    Path serverDirectory();

    /** Called after commands were registered at runtime, so clients receive the new tree. */
    void commandsChanged();
}
