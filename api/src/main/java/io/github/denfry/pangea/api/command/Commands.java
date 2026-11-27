package io.github.denfry.pangea.api.command;

/**
 * Command registration.
 *
 * <p>Register during {@code PangeaPlugin#enable}. Commands of a disabled plugin disappear from
 * clients' completion trees and stop executing.
 */
public interface Commands {

    /**
     * @throws IllegalStateException if another plugin already registered a command with that name
     */
    void register(CommandNode.Literal command);

    default void register(CommandNode.LiteralBuilder command) {
        register(command.build());
    }
}
