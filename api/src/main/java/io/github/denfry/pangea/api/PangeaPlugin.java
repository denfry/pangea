package io.github.denfry.pangea.api;

/**
 * Entry point of a Pangea plugin.
 *
 * <p>The class named in {@code pangea-plugin.json} must implement this interface and have a public
 * no-argument constructor. The runtime constructs it once and calls {@link #enable} after the
 * server has started. The constructor must not touch the server.
 */
public interface PangeaPlugin {

    /**
     * Called once when the plugin is enabled. Register commands, events and tasks here.
     *
     * @param context this plugin's view of the runtime
     * @throws Exception any failure; the runtime logs it with the plugin id and leaves the plugin
     *     disabled without affecting other plugins
     */
    void enable(PluginContext context) throws Exception;

    /**
     * Called once when the plugin is disabled (server shutdown). Tasks, event handlers and
     * commands are removed by the runtime; release anything else here.
     */
    default void disable() {}
}
