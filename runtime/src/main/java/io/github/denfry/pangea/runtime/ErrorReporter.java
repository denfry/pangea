package io.github.denfry.pangea.runtime;

/** Reports a failure in plugin code with enough context for an admin to know whom to blame. */
@FunctionalInterface
public interface ErrorReporter {

    /**
     * @param pluginId the plugin whose code failed
     * @param activity what the runtime was doing, for example {@code "event PlayerJoinEvent"}
     */
    void report(String pluginId, String activity, Throwable error);
}
