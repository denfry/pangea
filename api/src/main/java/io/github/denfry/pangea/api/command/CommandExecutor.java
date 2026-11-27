package io.github.denfry.pangea.api.command;

/** Runs a command. */
@FunctionalInterface
public interface CommandExecutor {

    /**
     * @throws CommandException to show the source a message and stop; any other exception is
     *     logged with the plugin id and the source sees a generic error
     */
    void execute(CommandContext context) throws CommandException;
}
