package io.github.denfry.pangea.runtime.scheduler;

import io.github.denfry.pangea.api.scheduler.Scheduler;
import io.github.denfry.pangea.api.scheduler.Task;
import io.github.denfry.pangea.api.scheduler.TaskContext;
import io.github.denfry.pangea.api.world.Entity;
import io.github.denfry.pangea.api.world.Location;
import io.github.denfry.pangea.runtime.ErrorReporter;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * One plugin's view of the platform scheduler. It attributes task failures to the plugin and
 * cancels every outstanding task when the plugin is disabled.
 */
public final class PluginScheduler implements Scheduler {

    private final Scheduler platform;
    private final String pluginId;
    private final ErrorReporter errors;
    private final Set<Task> live = ConcurrentHashMap.newKeySet();
    private volatile boolean closed;

    public PluginScheduler(Scheduler platform, String pluginId, ErrorReporter errors) {
        this.platform = Objects.requireNonNull(platform, "platform");
        this.pluginId = Objects.requireNonNull(pluginId, "pluginId");
        this.errors = Objects.requireNonNull(errors, "errors");
    }

    @Override
    public TaskContext global() {
        return new Tracked(platform.global(), "global task");
    }

    @Override
    public TaskContext region(Location location) {
        return new Tracked(platform.region(location), "region task");
    }

    @Override
    public TaskContext entity(Entity entity) {
        return new Tracked(platform.entity(entity), "entity task");
    }

    @Override
    public TaskContext entity(Entity entity, Runnable retired) {
        Objects.requireNonNull(retired, "retired");
        return new Tracked(platform.entity(entity, guard(retired, "entity retired callback")), "entity task");
    }

    @Override
    public TaskContext async() {
        return new Tracked(platform.async(), "async task");
    }

    /** Cancels all outstanding tasks and refuses new ones. */
    public void close() {
        closed = true;
        live.forEach(Task::cancel);
        live.clear();
    }

    private Runnable guard(Runnable task, String activity) {
        Objects.requireNonNull(task, "task");
        return () -> {
            try {
                task.run();
            } catch (RuntimeException | LinkageError e) {
                errors.report(pluginId, activity, e);
            }
        };
    }

    private final class Tracked implements TaskContext {
        private final TaskContext delegate;
        private final String activity;

        Tracked(TaskContext delegate, String activity) {
            this.delegate = delegate;
            this.activity = activity;
        }

        @Override
        public Task run(Runnable task) {
            return oneShot(task, delegate::run);
        }

        @Override
        public Task later(Runnable task, long delayTicks) {
            requirePositive(delayTicks, "delayTicks");
            return oneShot(task, r -> delegate.later(r, delayTicks));
        }

        @Override
        public Task every(Runnable task, long delayTicks, long periodTicks) {
            requirePositive(delayTicks, "delayTicks");
            requirePositive(periodTicks, "periodTicks");
            requireOpen();
            return track(delegate.every(guard(task, activity), delayTicks, periodTicks));
        }

        private Task oneShot(Runnable task, java.util.function.Function<Runnable, Task> schedule) {
            requireOpen();
            OneShot shot = new OneShot(guard(task, activity));
            Task scheduled = schedule.apply(shot);
            // The task may already have run on another thread; only track it if it hasn't.
            synchronized (shot) {
                if (shot.done) {
                    return scheduled;
                }
                shot.task = scheduled;
            }
            return track(scheduled);
        }

        private Task track(Task task) {
            live.add(task);
            if (closed) {
                task.cancel();
                live.remove(task);
            }
            return task;
        }
    }

    private final class OneShot implements Runnable {
        private final Runnable body;
        private boolean done;
        private Task task;

        OneShot(Runnable body) {
            this.body = body;
        }

        @Override
        public void run() {
            try {
                body.run();
            } finally {
                Task finished;
                synchronized (this) {
                    done = true;
                    finished = task;
                }
                if (finished != null) {
                    live.remove(finished);
                }
            }
        }
    }

    private void requireOpen() {
        if (closed) {
            throw new IllegalStateException(pluginId + " is disabled; it can no longer schedule tasks");
        }
    }

    private static void requirePositive(long value, String name) {
        if (value < 1) {
            throw new IllegalArgumentException(name + " must be at least 1, was " + value);
        }
    }
}
