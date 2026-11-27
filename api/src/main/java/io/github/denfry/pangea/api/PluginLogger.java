package io.github.denfry.pangea.api;

/** Logging for one plugin. Lines carry the plugin id so admins can tell plugins apart. */
public interface PluginLogger {

    void info(String message);

    void warn(String message);

    void error(String message, Throwable cause);
}
