package io.github.denfry.pangea.api.scheduler;

import io.github.denfry.pangea.api.world.Entity;
import io.github.denfry.pangea.api.world.Location;

/**
 * Runs work in an execution context. There is no "main thread": on Folia each context is a
 * different thread, on single-threaded platforms they all map to the server thread. Code that
 * respects contexts is correct on both.
 *
 * <ul>
 *   <li>{@link #global()}: server-wide state (game rules, weather, console).
 *   <li>{@link #region(Location)}: blocks and entities around a location.
 *   <li>{@link #entity(Entity)}: one entity, following it between regions.
 *   <li>{@link #async()}: off the game entirely; must not touch world state.
 * </ul>
 *
 * Tasks are cancelled automatically when the owning plugin is disabled.
 *
 * <p>On a proxy only {@link #async()} exists: there is no game world, so the other contexts throw
 * {@link UnsupportedOperationException}.
 */
public interface Scheduler {

    TaskContext global();

    TaskContext region(Location location);

    /** Same as {@link #entity(Entity, Runnable)} with nothing to run on retirement. */
    TaskContext entity(Entity entity);

    /**
     * @param retired runs instead of a task if the entity was removed before the task could run
     */
    TaskContext entity(Entity entity, Runnable retired);

    TaskContext async();
}
