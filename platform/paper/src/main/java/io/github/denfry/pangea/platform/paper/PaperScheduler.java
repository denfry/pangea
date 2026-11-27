package io.github.denfry.pangea.platform.paper;

import io.github.denfry.pangea.api.scheduler.Scheduler;
import io.github.denfry.pangea.api.scheduler.Task;
import io.github.denfry.pangea.api.scheduler.TaskContext;
import io.github.denfry.pangea.api.world.Entity;
import io.github.denfry.pangea.api.world.Location;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.plugin.Plugin;

/** Maps Pangea's execution contexts onto Paper's regionised schedulers (identical on Paper and Folia). */
final class PaperScheduler implements Scheduler {

    private static final long MILLIS_PER_TICK = 50;

    private final Plugin plugin;

    PaperScheduler(Plugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public TaskContext global() {
        var scheduler = plugin.getServer().getGlobalRegionScheduler();
        return new Context() {
            @Override
            ScheduledTask now(Consumer<ScheduledTask> task) {
                return scheduler.run(plugin, task);
            }

            @Override
            ScheduledTask delayed(Consumer<ScheduledTask> task, long delay) {
                return scheduler.runDelayed(plugin, task, delay);
            }

            @Override
            ScheduledTask repeating(Consumer<ScheduledTask> task, long delay, long period) {
                return scheduler.runAtFixedRate(plugin, task, delay, period);
            }
        };
    }

    @Override
    public TaskContext region(Location location) {
        World world = world(location.world());
        int cx = location.chunkX();
        int cz = location.chunkZ();
        var scheduler = plugin.getServer().getRegionScheduler();
        return new Context() {
            @Override
            ScheduledTask now(Consumer<ScheduledTask> task) {
                return scheduler.run(plugin, world, cx, cz, task);
            }

            @Override
            ScheduledTask delayed(Consumer<ScheduledTask> task, long delay) {
                return scheduler.runDelayed(plugin, world, cx, cz, task, delay);
            }

            @Override
            ScheduledTask repeating(Consumer<ScheduledTask> task, long delay, long period) {
                return scheduler.runAtFixedRate(plugin, world, cx, cz, task, delay, period);
            }
        };
    }

    @Override
    public TaskContext entity(Entity entity) {
        return entity(entity, null);
    }

    @Override
    public TaskContext entity(Entity entity, Runnable retired) {
        var scheduler = PaperEntities.bukkit(entity).getScheduler();
        return new Context() {
            @Override
            ScheduledTask now(Consumer<ScheduledTask> task) {
                return scheduler.run(plugin, task, retired);
            }

            @Override
            ScheduledTask delayed(Consumer<ScheduledTask> task, long delay) {
                return scheduler.runDelayed(plugin, task, retired, delay);
            }

            @Override
            ScheduledTask repeating(Consumer<ScheduledTask> task, long delay, long period) {
                return scheduler.runAtFixedRate(plugin, task, retired, delay, period);
            }
        };
    }

    @Override
    public TaskContext async() {
        var scheduler = plugin.getServer().getAsyncScheduler();
        return new Context() {
            @Override
            ScheduledTask now(Consumer<ScheduledTask> task) {
                return scheduler.runNow(plugin, task);
            }

            @Override
            ScheduledTask delayed(Consumer<ScheduledTask> task, long delay) {
                return scheduler.runDelayed(plugin, task, delay * MILLIS_PER_TICK, TimeUnit.MILLISECONDS);
            }

            @Override
            ScheduledTask repeating(Consumer<ScheduledTask> task, long delay, long period) {
                return scheduler.runAtFixedRate(plugin, task, delay * MILLIS_PER_TICK, period * MILLIS_PER_TICK,
                        TimeUnit.MILLISECONDS);
            }
        };
    }

    private World world(String key) {
        World world = plugin.getServer().getWorld(NamespacedKey.fromString(key));
        if (world == null) {
            throw new IllegalArgumentException("World is not loaded: " + key);
        }
        return world;
    }

    /** Adapts Paper's scheduling calls to {@link TaskContext}. */
    private abstract static class Context implements TaskContext {
        abstract ScheduledTask now(Consumer<ScheduledTask> task);

        abstract ScheduledTask delayed(Consumer<ScheduledTask> task, long delay);

        abstract ScheduledTask repeating(Consumer<ScheduledTask> task, long delay, long period);

        @Override
        public Task run(Runnable task) {
            return wrap(now(t -> task.run()));
        }

        @Override
        public Task later(Runnable task, long delayTicks) {
            return wrap(delayed(t -> task.run(), delayTicks));
        }

        @Override
        public Task every(Runnable task, long delayTicks, long periodTicks) {
            return wrap(repeating(t -> task.run(), delayTicks, periodTicks));
        }

        /** The entity scheduler returns null when the entity is already gone; that task never runs. */
        private static Task wrap(ScheduledTask scheduled) {
            if (scheduled == null) {
                return RetiredTask.INSTANCE;
            }
            return new Task() {
                @Override
                public void cancel() {
                    scheduled.cancel();
                }

                @Override
                public boolean cancelled() {
                    return scheduled.isCancelled();
                }
            };
        }
    }

    private enum RetiredTask implements Task {
        INSTANCE;

        @Override
        public void cancel() {}

        @Override
        public boolean cancelled() {
            return true;
        }
    }
}
