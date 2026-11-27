package io.github.denfry.pangea.runtime;

import io.github.denfry.pangea.api.PlatformInfo;
import io.github.denfry.pangea.api.PluginContext;
import io.github.denfry.pangea.api.PluginLogger;
import io.github.denfry.pangea.api.command.CommandNode;
import io.github.denfry.pangea.api.command.Commands;
import io.github.denfry.pangea.api.data.DataKey;
import io.github.denfry.pangea.api.data.DataType;
import io.github.denfry.pangea.api.event.Event;
import io.github.denfry.pangea.api.event.Events;
import io.github.denfry.pangea.api.scheduler.Scheduler;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Consumer;

final class RuntimePluginContext implements PluginContext {

    private final PangeaRuntime runtime;
    private final PluginDescriptor descriptor;
    private final Scheduler scheduler;
    private final PluginLogger logger;

    RuntimePluginContext(PangeaRuntime runtime, PluginDescriptor descriptor, Scheduler scheduler) {
        this.runtime = runtime;
        this.descriptor = descriptor;
        this.scheduler = scheduler;
        this.logger = runtime.platform().logger(descriptor.id());
    }

    @Override
    public String id() {
        return descriptor.id();
    }

    @Override
    public String version() {
        return descriptor.version();
    }

    @Override
    public PluginLogger logger() {
        return logger;
    }

    @Override
    public Path dataDirectory() {
        Path dir = runtime.pangeaDirectory().resolve("data").resolve(descriptor.id());
        try {
            return Files.createDirectories(dir);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot create " + dir, e);
        }
    }

    @Override
    public PlatformInfo platform() {
        return runtime.platform().info();
    }

    @Override
    public Scheduler scheduler() {
        return scheduler;
    }

    @Override
    public Commands commands() {
        return (CommandNode.Literal command) -> runtime.commands().register(descriptor.id(), command);
    }

    @Override
    public Events events() {
        return new Events() {
            @Override
            public <E extends Event> Subscription on(Class<E> type, Priority priority, Consumer<? super E> handler) {
                return runtime.events().subscribe(descriptor.id(), type, priority, handler);
            }
        };
    }

    @Override
    public <T> DataKey<T> dataKey(String name, DataType<T> type) {
        return new DataKey<>(descriptor.id(), name, type);
    }
}
