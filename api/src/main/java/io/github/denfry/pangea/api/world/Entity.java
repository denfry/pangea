package io.github.denfry.pangea.api.world;

import java.util.UUID;

/**
 * A live handle to an entity.
 *
 * <p>Threading: {@link #uuid()} is safe from any thread. Everything else must be called from this
 * entity's execution context (its event handlers, or tasks scheduled with
 * {@code scheduler().entity(entity)}).
 */
public interface Entity {

    UUID uuid();

    /** Current position. Entity context only. */
    Location location();
}
