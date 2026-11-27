package io.github.denfry.pangea.runtime;

import io.github.denfry.pangea.api.PangeaPlugin;
import io.github.denfry.pangea.runtime.scheduler.PluginScheduler;
import java.util.Optional;

/** A plugin the runtime knows about, and its state. */
public final class LoadedPlugin {

    public enum State {
        LOADED,
        ENABLED,
        FAILED,
        DISABLED
    }

    private final PluginDescriptor descriptor;
    private final PluginClassLoader classLoader;
    private final PangeaPlugin instance;
    private final PluginScheduler scheduler;
    private volatile State state = State.LOADED;
    private volatile String failure;

    LoadedPlugin(PluginDescriptor descriptor, PluginClassLoader classLoader, PangeaPlugin instance,
            PluginScheduler scheduler) {
        this.descriptor = descriptor;
        this.classLoader = classLoader;
        this.instance = instance;
        this.scheduler = scheduler;
    }

    public PluginDescriptor descriptor() {
        return descriptor;
    }

    public State state() {
        return state;
    }

    /** Why the plugin failed to enable, if it did. */
    public Optional<String> failure() {
        return Optional.ofNullable(failure);
    }

    PluginClassLoader classLoader() {
        return classLoader;
    }

    PangeaPlugin instance() {
        return instance;
    }

    PluginScheduler scheduler() {
        return scheduler;
    }

    void state(State state) {
        this.state = state;
    }

    void fail(String reason) {
        this.failure = reason;
        this.state = State.FAILED;
    }
}
