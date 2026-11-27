package io.github.denfry.pangea.runtime;

import java.net.MalformedURLException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Path;
import java.util.Enumeration;
import java.util.List;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

/**
 * Loads one plugin. It sees the JDK, the classes in {@link #SHARED_PACKAGES} (served by the
 * runtime's own class loader) and the plugin jar. Platform classes such as {@code org.bukkit} or
 * {@code net.minecraft} are invisible, so a plugin that imports them fails on every platform, not
 * only on the ones its author did not test.
 */
public final class PluginClassLoader extends URLClassLoader {

    /** Packages a plugin compiles against and must not bundle. */
    static final List<String> SHARED_PACKAGES = List.of("io.github.denfry.pangea.api.", "net.kyori.");

    /** Jar paths that indicate a bundled copy of a shared library (the cause of "jar hell"). */
    private static final List<String> FORBIDDEN_ENTRIES =
            List.of("io/github/denfry/pangea/api/", "io/github/denfry/pangea/runtime/", "net/kyori/",
                    "com/mojang/brigadier/");

    static {
        registerAsParallelCapable();
    }

    private final ClassLoader runtimeLoader;

    PluginClassLoader(String pluginId, Path jar, ClassLoader runtimeLoader) throws MalformedURLException {
        super("pangea-plugin-" + pluginId, new URL[] {jar.toUri().toURL()}, ClassLoader.getPlatformClassLoader());
        this.runtimeLoader = runtimeLoader;
    }

    static boolean isShared(String className) {
        for (String prefix : SHARED_PACKAGES) {
            if (className.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }

    /** Rejects jars that bundle classes the runtime provides. */
    static void verifyContents(JarFile jar, String pluginId) throws InvalidPluginException {
        Enumeration<JarEntry> entries = jar.entries();
        while (entries.hasMoreElements()) {
            String name = entries.nextElement().getName();
            for (String forbidden : FORBIDDEN_ENTRIES) {
                if (name.startsWith(forbidden) && name.endsWith(".class")) {
                    throw new InvalidPluginException(pluginId + " bundles " + name.replace('/', '.')
                            + ". Pangea, Adventure and Brigadier are provided by the runtime; mark them"
                            + " compileOnly instead of shading them.");
                }
            }
        }
    }

    @Override
    protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
        if (isShared(name)) {
            return runtimeLoader.loadClass(name);
        }
        return super.loadClass(name, resolve);
    }
}
