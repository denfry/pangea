package io.github.denfry.pangea.api.command;

import java.util.Objects;
import net.kyori.adventure.text.Component;

/** Ends a command with a message for the source. Not logged: it is an expected outcome. */
public final class CommandException extends Exception {

    private final transient Component feedback;

    public CommandException(Component feedback) {
        super(null, null, false, false);
        this.feedback = Objects.requireNonNull(feedback, "feedback");
    }

    public Component feedback() {
        return feedback;
    }
}
