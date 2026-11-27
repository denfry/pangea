package org.example.testplugins;

import io.github.denfry.pangea.api.PangeaPlugin;
import io.github.denfry.pangea.api.PluginContext;

/**
 * Packed into a jar without {@link Outside}: stands in for a plugin that imports a platform class
 * such as {@code org.bukkit.Bukkit}.
 */
public final class LeakyPlugin implements PangeaPlugin {

    private static final Object PLATFORM_OBJECT = new Outside();

    @Override
    public void enable(PluginContext context) {
        context.logger().info(PLATFORM_OBJECT.toString());
    }

    /** Lives on the test classpath only. */
    public static final class Outside {}
}
