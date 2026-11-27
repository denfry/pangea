package io.github.denfry.pangea.api.scheduler;

/**
 * One execution context. Delays and periods are in game ticks (1 tick = 50 ms); asynchronous
 * contexts convert them to wall-clock time.
 */
public interface TaskContext {

    /** Runs the task as soon as possible, at the earliest on the next tick. */
    Task run(Runnable task);

    /** @param delayTicks at least 1 */
    Task later(Runnable task, long delayTicks);

    /**
     * @param delayTicks at least 1
     * @param periodTicks at least 1
     */
    Task every(Runnable task, long delayTicks, long periodTicks);
}
