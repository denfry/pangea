package io.github.denfry.pangea.api.scheduler;

/** A scheduled task. */
public interface Task {

    /** Prevents future runs. Has no effect on a run already in progress. Idempotent. */
    void cancel();

    boolean cancelled();
}
