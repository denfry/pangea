package io.github.denfry.pangea.runtime;

import io.github.denfry.pangea.api.Environment;
import io.github.denfry.pangea.api.PangeaPlugin;
import io.github.denfry.pangea.api.PluginLogger;
import io.github.denfry.pangea.runtime.command.CommandRegistry;
import io.github.denfry.pangea.runtime.event.EventBus;
import io.github.denfry.pangea.runtime.scheduler.PluginScheduler;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.stream.Stream;

/**
 * The platform-neutral core. An adapter creates it, calls {@link #start()} once the server can run
 * plugin code, and {@link #stop()} on shutdown.
 */
public final class PangeaRuntime {

    /** Owner id of the runtime's own commands. */
    public static final String RUNTIME_ID = "pangea";

    private final Platform platform;
    private final PluginLogger log;
    private final ErrorReporter errors;
    private final EventBus events;
    private final CommandRegistry commands = new CommandRegistry();
    private final List<LoadedPlugin> plugins = new CopyOnWriteArrayList<>();
    private volatile boolean started;

    public PangeaRuntime(Platform platform) {
        this.platform = Objects.requireNonNull(platform, "platform");
        this.log = platform.logger(RUNTIME_ID);
        this.errors = (pluginId, activity, error) ->
                platform.logger(pluginId).error(activity + " failed in plugin '" + pluginId + "'", error);
        this.events = new EventBus(errors);
        commands.register(RUNTIME_ID, PangeaCommand.create(this));
    }

    public Platform platform() {
        return platform;
    }

    public EventBus events() {
        return events;
    }

    public CommandRegistry commands() {
        return commands;
    }

    public ErrorReporter errors() {
        return errors;
    }

    public List<LoadedPlugin> plugins() {
        return List.copyOf(plugins);
    }

    /** Whether a plugin's commands and handlers may run. The runtime itself is always enabled. */
    public boolean isEnabled(String pluginId) {
        if (RUNTIME_ID.equals(pluginId)) {
            return true;
        }
        for (LoadedPlugin plugin : plugins) {
            if (plugin.descriptor().id().equals(pluginId)) {
                return plugin.state() == LoadedPlugin.State.ENABLED;
            }
        }
        return false;
    }

    Path pangeaDirectory() {
        return platform.serverDirectory().resolve("pangea");
    }

    /** Loads every plugin jar from {@code pangea/plugins} and enables them in file-name order. */
    public void start() {
        if (started) {
            throw new IllegalStateException("Pangea runtime already started");
        }
        started = true;
        Path dir = pangeaDirectory().resolve("plugins");
        List<Path> jars;
        try {
            Files.createDirectories(dir);
            try (Stream<Path> files = Files.list(dir)) {
                jars = files.filter(p -> p.getFileName().toString().endsWith(".jar")).sorted().toList();
            }
        } catch (IOException e) {
            log.error("Cannot read " + dir + "; no Pangea plugins will load", e);
            return;
        }

        for (Path jar : jars) {
            try {
                load(jar).ifPresent(plugins::add);
            } catch (InvalidPluginException e) {
                log.warn("Skipping " + jar.getFileName() + ": " + e.getMessage());
            }
        }
        for (LoadedPlugin plugin : plugins) {
            enable(plugin);
        }
        logSummary();
        platform.commandsChanged();
    }

    /** Disables enabled plugins in reverse order and releases their class loaders. */
    public void stop() {
        List<LoadedPlugin> reversed = new ArrayList<>(plugins);
        java.util.Collections.reverse(reversed);
        for (LoadedPlugin plugin : reversed) {
            String id = plugin.descriptor().id();
            if (plugin.state() == LoadedPlugin.State.ENABLED) {
                plugin.state(LoadedPlugin.State.DISABLED);
                try {
                    plugin.instance().disable();
                } catch (RuntimeException | LinkageError e) {
                    errors.report(id, "disable", e);
                }
            }
            cleanUp(plugin);
            try {
                plugin.classLoader().close();
            } catch (IOException e) {
                log.warn("Could not close class loader of " + id + ": " + e.getMessage());
            }
        }
    }

    /** Empty when the plugin has no entrypoint for this platform's environment. */
    private Optional<LoadedPlugin> load(Path jarPath) throws InvalidPluginException {
        PluginDescriptor descriptor;
        try (JarFile jar = new JarFile(jarPath.toFile())) {
            JarEntry entry = jar.getJarEntry(PluginDescriptor.FILE_NAME);
            if (entry == null) {
                throw new InvalidPluginException("no " + PluginDescriptor.FILE_NAME + " in the jar");
            }
            try (Reader reader = new InputStreamReader(jar.getInputStream(entry), StandardCharsets.UTF_8)) {
                descriptor = PluginDescriptor.parse(reader);
            }
            PluginClassLoader.verifyContents(jar, descriptor.id());
        } catch (IOException e) {
            throw new InvalidPluginException("cannot read the jar: " + e.getMessage(), e);
        }

        String id = descriptor.id();
        if (!ApiVersion.CURRENT.satisfies(descriptor.api())) {
            throw new InvalidPluginException(id + " " + descriptor.version() + " needs Pangea API "
                    + descriptor.api() + ", this runtime provides " + ApiVersion.CURRENT
                    + ". Update the plugin or the runtime.");
        }
        for (LoadedPlugin other : plugins) {
            if (other.descriptor().id().equals(id)) {
                throw new InvalidPluginException("another jar already provides plugin id '" + id + "'");
            }
        }
        Environment environment = platform.info().environment();
        Optional<String> entrypoint = descriptor.entrypoint(environment);
        if (entrypoint.isEmpty()) {
            log.info(id + " " + descriptor.version() + " has no " + environment.name().toLowerCase(Locale.ROOT)
                    + " entrypoint; not loaded here");
            return Optional.empty();
        }
        String entrypointClass = entrypoint.get();

        PluginClassLoader loader;
        try {
            loader = new PluginClassLoader(id, jarPath, PangeaRuntime.class.getClassLoader());
        } catch (IOException e) {
            throw new InvalidPluginException("cannot open the jar: " + e.getMessage(), e);
        }
        try {
            Class<?> type = Class.forName(entrypointClass, true, loader);
            if (!PangeaPlugin.class.isAssignableFrom(type)) {
                throw new InvalidPluginException(id + ": " + type.getName() + " does not implement PangeaPlugin");
            }
            PangeaPlugin instance = (PangeaPlugin) type.getDeclaredConstructor().newInstance();
            PluginScheduler scheduler = new PluginScheduler(platform.scheduler(), id, errors);
            return Optional.of(new LoadedPlugin(descriptor, loader, instance, scheduler));
        } catch (InvalidPluginException e) {
            closeQuietly(loader);
            throw e;
        } catch (ClassNotFoundException e) {
            closeQuietly(loader);
            throw new InvalidPluginException(id + ": entrypoint class not found: " + entrypointClass, e);
        } catch (LinkageError e) {
            closeQuietly(loader);
            throw new InvalidPluginException(id + " uses a class outside the Pangea API (" + e.getMessage()
                    + "). Pangea plugins cannot reference platform classes.", e);
        } catch (ReflectiveOperationException | RuntimeException e) {
            closeQuietly(loader);
            throw new InvalidPluginException(id + ": cannot construct " + entrypointClass
                    + " (needs a public no-argument constructor): " + e, e);
        }
    }

    private void enable(LoadedPlugin plugin) {
        String id = plugin.descriptor().id();
        // Enabled before enable() runs, so commands and events registered there are live at once.
        plugin.state(LoadedPlugin.State.ENABLED);
        try {
            plugin.instance().enable(new RuntimePluginContext(this, plugin.descriptor(), plugin.scheduler()));
        } catch (Exception | LinkageError e) {
            plugin.fail(e.toString());
            errors.report(id, "enable", e);
            cleanUp(plugin);
        }
    }

    private void cleanUp(LoadedPlugin plugin) {
        events.unsubscribeAll(plugin.descriptor().id());
        plugin.scheduler().close();
    }

    private void logSummary() {
        var info = platform.info();
        log.info("Pangea API " + ApiVersion.CURRENT + " on " + info.name() + " " + info.minecraftVersion()
                + ": " + plugins.size() + " plugin(s)");
        for (LoadedPlugin plugin : plugins) {
            PluginDescriptor d = plugin.descriptor();
            log.info("  " + d.id() + " " + d.version() + " - " + plugin.state().name().toLowerCase(java.util.Locale.ROOT)
                    + plugin.failure().map(f -> " (" + f + ")").orElse(""));
        }
    }

    private void closeQuietly(PluginClassLoader loader) {
        try {
            loader.close();
        } catch (IOException e) {
            log.warn("Could not close a class loader: " + e.getMessage());
        }
    }
}
