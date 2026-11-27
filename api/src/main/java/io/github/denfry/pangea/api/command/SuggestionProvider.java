package io.github.denfry.pangea.api.command;

import java.util.Collection;

/**
 * Completion candidates for an argument. Runs in the source's execution context, like the command
 * itself. Filtering by the typed prefix is done by the runtime.
 */
@FunctionalInterface
public interface SuggestionProvider {

    Collection<String> suggest(CommandSource source);
}
