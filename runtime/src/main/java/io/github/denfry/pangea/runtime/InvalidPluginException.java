package io.github.denfry.pangea.runtime;

/** A plugin jar that cannot be loaded. The message is written for server admins. */
public final class InvalidPluginException extends Exception {

    public InvalidPluginException(String message) {
        super(message);
    }

    public InvalidPluginException(String message, Throwable cause) {
        super(message, cause);
    }
}
