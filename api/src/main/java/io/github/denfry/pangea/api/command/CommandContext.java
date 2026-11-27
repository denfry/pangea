package io.github.denfry.pangea.api.command;

/** The state of one command execution. Runs in the source's execution context. */
public interface CommandContext {

    CommandSource source();

    /**
     * The parsed value of an argument on the executed path.
     *
     * @throws IllegalArgumentException if there is no such argument or it has another type
     */
    <T> T argument(String name, Class<T> type);
}
