package io.github.denfry.pangea.runtime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.denfry.pangea.api.Environment;
import io.github.denfry.pangea.api.PlatformInfo;
import io.github.denfry.pangea.api.PluginLogger;
import io.github.denfry.pangea.api.scheduler.Scheduler;
import io.github.denfry.pangea.api.scheduler.Task;
import io.github.denfry.pangea.api.scheduler.TaskContext;
import io.github.denfry.pangea.api.world.Entity;
import io.github.denfry.pangea.api.world.Location;
import org.example.testplugins.GoodPlugin;
import org.example.testplugins.LeakyPlugin;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Loads real plugin jars through the runtime, with a platform that records what happens. */
class PangeaRuntimeTest {

    @TempDir
    Path server;

    final List<String> log = new ArrayList<>();
    final List<Task> cancelled = new ArrayList<>();
    Environment environment = Environment.SERVER;

    @Test
    void loadsEnablesAndStopsAPlugin() throws IOException {
        writePluginJar("good.jar", "good", "0.1", GoodPlugin.class);
        PangeaRuntime runtime = new PangeaRuntime(new RecordingPlatform());

        runtime.start();

        assertTrue(runtime.isEnabled("good"));
        assertTrue(runtime.commands().all().stream().anyMatch(c -> c.node().name().equals("good")));
        assertTrue(log.contains("good INFO enabled"), log.toString());

        runtime.stop();

        assertFalse(runtime.isEnabled("good"));
        assertTrue(log.contains("good INFO disabled"), log.toString());
        assertEquals(1, cancelled.size(), "the repeating task must be cancelled on stop");
    }

    @Test
    void aPluginWithoutAnEntrypointForThisEnvironmentIsNotLoaded() throws IOException {
        writePluginJar("good.jar", "good", "0.1", GoodPlugin.class);
        environment = Environment.PROXY;
        PangeaRuntime runtime = new PangeaRuntime(new RecordingPlatform());

        runtime.start();

        assertTrue(runtime.plugins().isEmpty());
        assertFalse(log.stream().anyMatch(l -> l.contains("WARN")), log.toString());
        assertTrue(log.stream().anyMatch(l -> l.contains("good 1.0 has no proxy entrypoint")), log.toString());
        runtime.stop();
    }

    @Test
    void pluginClassesComeFromThePluginJarNotTheTestClasspath() throws Exception {
        writePluginJar("good.jar", "good", "0.1", GoodPlugin.class);
        PangeaRuntime runtime = new PangeaRuntime(new RecordingPlatform());
        runtime.start();

        ClassLoader pluginLoader = runtime.plugins().getFirst().classLoader();
        assertNotSame(GoodPlugin.class, Class.forName(GoodPlugin.class.getName(), false, pluginLoader));
        // ...while the API is shared, so the plugin's PangeaPlugin is the runtime's PangeaPlugin.
        assertEquals(io.github.denfry.pangea.api.PangeaPlugin.class,
                Class.forName(io.github.denfry.pangea.api.PangeaPlugin.class.getName(), false, pluginLoader));
        runtime.stop(); // releases the jar; Windows cannot delete an open file
    }

    @Test
    void referencingClassesOutsideTheApiIsRefusedAtLoad() throws IOException {
        // LeakyPlugin touches a test-classpath class that is neither in its jar nor in the API.
        writePluginJar("leaky.jar", "leaky", "0.1", LeakyPlugin.class);
        PangeaRuntime runtime = new PangeaRuntime(new RecordingPlatform());

        runtime.start();

        assertTrue(runtime.plugins().isEmpty());
        assertTrue(log.stream().anyMatch(l -> l.startsWith("pangea WARN Skipping leaky.jar")
                && l.contains("outside the Pangea API")), log.toString());
    }

    @Test
    void incompatibleApiVersionsAreExplained() throws IOException {
        writePluginJar("future.jar", "future", "9.0", GoodPlugin.class);
        PangeaRuntime runtime = new PangeaRuntime(new RecordingPlatform());

        runtime.start();

        assertTrue(log.stream().anyMatch(l -> l.contains("needs Pangea API 9.0, this runtime provides 0.1")),
                log.toString());
    }

    @Test
    void bundledAdventureIsRejected() throws IOException {
        Path jar = writePluginJar("fat.jar", "fat", "0.1", GoodPlugin.class);
        appendEntry(jar, "net/kyori/adventure/text/Component.class", new byte[] {0});
        PangeaRuntime runtime = new PangeaRuntime(new RecordingPlatform());

        runtime.start();

        assertTrue(log.stream().anyMatch(l -> l.contains("bundles net.kyori.adventure.text.Component.class")),
                log.toString());
    }

    private Path writePluginJar(String file, String id, String api, Class<?> entrypoint) throws IOException {
        Path dir = Files.createDirectories(server.resolve("pangea/plugins"));
        Path jar = dir.resolve(file);
        try (JarOutputStream out = new JarOutputStream(Files.newOutputStream(jar))) {
            out.putNextEntry(new JarEntry(PluginDescriptor.FILE_NAME));
            out.write(("{\"id\":\"" + id + "\",\"version\":\"1.0\",\"api\":\"" + api
                    + "\",\"entrypoints\":{\"server\":\"" + entrypoint.getName() + "\"}}")
                    .getBytes(StandardCharsets.UTF_8));
            String path = entrypoint.getName().replace('.', '/') + ".class";
            out.putNextEntry(new JarEntry(path));
            try (InputStream in = entrypoint.getClassLoader().getResourceAsStream(path)) {
                in.transferTo(out);
            }
        }
        return jar;
    }

    private static void appendEntry(Path jar, String name, byte[] content) throws IOException {
        Path copy = jar.resolveSibling(jar.getFileName() + ".tmp");
        try (var in = new java.util.jar.JarInputStream(Files.newInputStream(jar));
                JarOutputStream out = new JarOutputStream(Files.newOutputStream(copy))) {
            for (JarEntry e = in.getNextJarEntry(); e != null; e = in.getNextJarEntry()) {
                out.putNextEntry(new JarEntry(e.getName()));
                in.transferTo(out);
            }
            out.putNextEntry(new JarEntry(name));
            ((OutputStream) out).write(content);
        }
        Files.move(copy, jar, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
    }

    /** Runs nothing; records scheduled tasks so the test can check cancellation. */
    final class RecordingPlatform implements Platform {
        @Override
        public PlatformInfo info() {
            return new PlatformInfo("test", environment, "26.3", false);
        }

        @Override
        public PluginLogger logger(String name) {
            return new PluginLogger() {
                @Override
                public void info(String message) {
                    log.add(name + " INFO " + message);
                }

                @Override
                public void warn(String message) {
                    log.add(name + " WARN " + message);
                }

                @Override
                public void error(String message, Throwable cause) {
                    log.add(name + " ERROR " + message + ": " + cause);
                }
            };
        }

        @Override
        public Scheduler scheduler() {
            TaskContext context = new TaskContext() {
                @Override
                public Task run(Runnable task) {
                    return newTask();
                }

                @Override
                public Task later(Runnable task, long delayTicks) {
                    return newTask();
                }

                @Override
                public Task every(Runnable task, long delayTicks, long periodTicks) {
                    return newTask();
                }
            };
            return new Scheduler() {
                @Override
                public TaskContext global() {
                    return context;
                }

                @Override
                public TaskContext region(Location location) {
                    return context;
                }

                @Override
                public TaskContext entity(Entity entity) {
                    return context;
                }

                @Override
                public TaskContext entity(Entity entity, Runnable retired) {
                    return context;
                }

                @Override
                public TaskContext async() {
                    return context;
                }
            };
        }

        private Task newTask() {
            return new Task() {
                boolean done;

                @Override
                public void cancel() {
                    done = true;
                    cancelled.add(this);
                }

                @Override
                public boolean cancelled() {
                    return done;
                }
            };
        }

        @Override
        public Path serverDirectory() {
            return server;
        }

        @Override
        public void commandsChanged() {}
    }
}
