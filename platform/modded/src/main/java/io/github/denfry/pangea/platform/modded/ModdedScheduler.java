package io.github.denfry.pangea.platform.modded;

import io.github.denfry.pangea.api.scheduler.Scheduler;
import io.github.denfry.pangea.api.scheduler.Task;
import io.github.denfry.pangea.api.scheduler.TaskContext;
import io.github.denfry.pangea.api.world.Entity;
import io.github.denfry.pangea.api.world.Location;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;
import net.minecraft.server.MinecraftServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Vanilla runs the game on one thread, so the global, region and entity contexts all mean "the
 * server thread, on a later tick". Entity tasks additionally stop, and run their retired callback,
 * once the entity is gone. Async work uses a small daemon pool.
 */
final class ModdedScheduler implements Scheduler {

    private static final long MILLIS_PER_TICK = 50;
    private static final Logger LOG = LoggerFactory.getLogger("Pangea");

    private final MinecraftServer server;
    private final PriorityQueue<Entry> queue =
            new PriorityQueue<>(Comparator.comparingLong(Entry::due).thenComparingLong(Entry::sequence));
    private final ScheduledExecutorService async;
    private long currentTick;
    private long sequence;

    ModdedScheduler(MinecraftServer server) {
        this.server = server;
        AtomicInteger threads = new AtomicInteger();
        this.async = Executors.newScheduledThreadPool(2, runnable -> {
            Thread thread = new Thread(runnable, "Pangea async " + threads.incrementAndGet());
            thread.setDaemon(true);
            return thread;
        });
    }

    /** Runs due tasks; called at the end of every server tick, on the server thread. */
    void tick() {
        List<Entry> due = new ArrayList<>();
        synchronized (this) {
            currentTick++;
            while (!queue.isEmpty() && queue.peek().due <= currentTick) {
                due.add(queue.poll());
            }
        }
        for (Entry entry : due) {
            if (entry.cancelled()) {
                continue;
            }
            if (!entry.alive.getAsBoolean()) {
                entry.cancel();
                runSafely(entry.retired);
                continue;
            }
            runSafely(entry.task);
            if (entry.period > 0 && !entry.cancelled()) {
                synchronized (this) {
                    entry.due = currentTick + entry.period;
                    entry.sequence = ++sequence;
                    queue.add(entry);
                }
            }
        }
    }

    void shutdown() {
        async.shutdownNow();
        synchronized (this) {
            queue.forEach(Entry::cancel);
            queue.clear();
        }
    }

    @Override
    public TaskContext global() {
        return new ServerThread(() -> true, null);
    }

    @Override
    public TaskContext region(Location location) {
        if (server.getLevel(ModdedWorlds.key(location.world())) == null) {
            throw new IllegalArgumentException("World is not loaded: " + location.world());
        }
        return new ServerThread(() -> true, null);
    }

    @Override
    public TaskContext entity(Entity entity) {
        return entity(entity, null);
    }

    @Override
    public TaskContext entity(Entity entity, Runnable retired) {
        if (!(entity instanceof ModdedServerPlayer player)) {
            throw new IllegalArgumentException("Not an entity of this platform: " + entity);
        }
        return new ServerThread(player::isOnline, retired);
    }

    @Override
    public TaskContext async() {
        return new TaskContext() {
            @Override
            public Task run(Runnable task) {
                return wrap(async.schedule(task, 0, TimeUnit.MILLISECONDS));
            }

            @Override
            public Task later(Runnable task, long delayTicks) {
                return wrap(async.schedule(task, delayTicks * MILLIS_PER_TICK, TimeUnit.MILLISECONDS));
            }

            @Override
            public Task every(Runnable task, long delayTicks, long periodTicks) {
                return wrap(async.scheduleAtFixedRate(task, delayTicks * MILLIS_PER_TICK,
                        periodTicks * MILLIS_PER_TICK, TimeUnit.MILLISECONDS));
            }

            private Task wrap(ScheduledFuture<?> future) {
                return new Task() {
                    @Override
                    public void cancel() {
                        future.cancel(false);
                    }

                    @Override
                    public boolean cancelled() {
                        return future.isCancelled();
                    }
                };
            }
        };
    }

    private Task schedule(Runnable task, long delay, long period, BooleanSupplier alive, Runnable retired) {
        synchronized (this) {
            Entry entry = new Entry(task, currentTick + delay, period, ++sequence, alive, retired);
            queue.add(entry);
            return entry;
        }
    }

    private static void runSafely(Runnable runnable) {
        if (runnable == null) {
            return;
        }
        try {
            runnable.run();
        } catch (RuntimeException | LinkageError e) {
            // Plugin tasks are already guarded per plugin; this protects the server tick itself.
            LOG.error("Pangea scheduled task failed", e);
        }
    }

    private final class ServerThread implements TaskContext {
        private final BooleanSupplier alive;
        private final Runnable retired;

        ServerThread(BooleanSupplier alive, Runnable retired) {
            this.alive = alive;
            this.retired = retired;
        }

        @Override
        public Task run(Runnable task) {
            return schedule(task, 1, 0, alive, retired);
        }

        @Override
        public Task later(Runnable task, long delayTicks) {
            return schedule(task, delayTicks, 0, alive, retired);
        }

        @Override
        public Task every(Runnable task, long delayTicks, long periodTicks) {
            return schedule(task, delayTicks, periodTicks, alive, retired);
        }
    }

    /** A queued task. Repeating tasks are put back into the queue with a new due tick. */
    private static final class Entry implements Task {
        final Runnable task;
        final long period;
        final BooleanSupplier alive;
        final Runnable retired;
        long due;
        long sequence;
        private volatile boolean cancelled;

        Entry(Runnable task, long due, long period, long sequence, BooleanSupplier alive, Runnable retired) {
            this.task = task;
            this.due = due;
            this.period = period;
            this.sequence = sequence;
            this.alive = alive;
            this.retired = retired;
        }

        long due() {
            return due;
        }

        long sequence() {
            return sequence;
        }

        @Override
        public void cancel() {
            cancelled = true;
        }

        @Override
        public boolean cancelled() {
            return cancelled;
        }
    }
}
