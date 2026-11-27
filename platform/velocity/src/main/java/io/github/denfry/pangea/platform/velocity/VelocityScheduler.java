package io.github.denfry.pangea.platform.velocity;

import com.velocitypowered.api.proxy.ProxyServer;
import com.velocitypowered.api.scheduler.ScheduledTask;
import com.velocitypowered.api.scheduler.TaskStatus;
import io.github.denfry.pangea.api.scheduler.Scheduler;
import io.github.denfry.pangea.api.scheduler.Task;
import io.github.denfry.pangea.api.scheduler.TaskContext;
import io.github.denfry.pangea.api.world.Entity;
import io.github.denfry.pangea.api.world.Location;
import java.util.concurrent.TimeUnit;

/** Velocity's scheduler as the async context. A proxy has no game world, so the game contexts do not exist. */
final class VelocityScheduler implements Scheduler {

    private static final long MILLIS_PER_TICK = 50;

    private final ProxyServer proxy;
    private final Object plugin;

    VelocityScheduler(ProxyServer proxy, Object plugin) {
        this.proxy = proxy;
        this.plugin = plugin;
    }

    @Override
    public TaskContext global() {
        throw noGameContext("global");
    }

    @Override
    public TaskContext region(Location location) {
        throw noGameContext("region");
    }

    @Override
    public TaskContext entity(Entity entity) {
        throw noGameContext("entity");
    }

    @Override
    public TaskContext entity(Entity entity, Runnable retired) {
        throw noGameContext("entity");
    }

    private static UnsupportedOperationException noGameContext(String context) {
        return new UnsupportedOperationException(
                "A proxy has no game world, so there is no " + context + " context; use scheduler().async()");
    }

    @Override
    public TaskContext async() {
        return new TaskContext() {
            @Override
            public Task run(Runnable task) {
                return wrap(proxy.getScheduler().buildTask(plugin, task).schedule());
            }

            @Override
            public Task later(Runnable task, long delayTicks) {
                return wrap(proxy.getScheduler().buildTask(plugin, task)
                        .delay(delayTicks * MILLIS_PER_TICK, TimeUnit.MILLISECONDS)
                        .schedule());
            }

            @Override
            public Task every(Runnable task, long delayTicks, long periodTicks) {
                return wrap(proxy.getScheduler().buildTask(plugin, task)
                        .delay(delayTicks * MILLIS_PER_TICK, TimeUnit.MILLISECONDS)
                        .repeat(periodTicks * MILLIS_PER_TICK, TimeUnit.MILLISECONDS)
                        .schedule());
            }
        };
    }

    private static Task wrap(ScheduledTask scheduled) {
        return new Task() {
            @Override
            public void cancel() {
                scheduled.cancel();
            }

            @Override
            public boolean cancelled() {
                return scheduled.status() == TaskStatus.CANCELLED;
            }
        };
    }
}
