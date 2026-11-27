package io.github.denfry.pangea.runtime.event;

import io.github.denfry.pangea.api.event.Event;
import io.github.denfry.pangea.api.event.Events.Priority;
import io.github.denfry.pangea.api.event.Events.Subscription;
import io.github.denfry.pangea.runtime.ErrorReporter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

/**
 * Dispatches Pangea events to plugin handlers. Thread-safe: on Folia, events for different regions
 * are posted concurrently. Subscribing is rare and copies the handler list; posting reads a
 * snapshot without locking.
 */
public final class EventBus {

    private static final Comparator<Handler> ORDER =
            Comparator.comparing(Handler::priority).thenComparingLong(Handler::sequence);

    private final ErrorReporter errors;
    private final AtomicLong sequence = new AtomicLong();
    private volatile List<Handler> handlers = List.of();

    public EventBus(ErrorReporter errors) {
        this.errors = Objects.requireNonNull(errors, "errors");
    }

    public <E extends Event> Subscription subscribe(
            String pluginId, Class<E> type, Priority priority, Consumer<? super E> handler) {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(priority, "priority");
        Objects.requireNonNull(handler, "handler");
        Handler entry = new Handler(pluginId, type, priority, sequence.incrementAndGet(),
                event -> handler.accept(type.cast(event)));
        synchronized (this) {
            List<Handler> next = new ArrayList<>(handlers);
            next.add(entry);
            next.sort(ORDER);
            handlers = List.copyOf(next);
        }
        return () -> remove(h -> h == entry);
    }

    /** Removes every handler of a plugin; called when it is disabled. */
    public void unsubscribeAll(String pluginId) {
        remove(h -> h.pluginId.equals(pluginId));
    }

    /** Delivers an event to every matching handler; a failing handler doesn't stop the others. */
    public void post(Event event) {
        for (Handler handler : handlers) {
            if (handler.type.isInstance(event)) {
                try {
                    handler.consumer.accept(event);
                } catch (RuntimeException | LinkageError e) {
                    errors.report(handler.pluginId, "event " + handler.type.getSimpleName(), e);
                }
            }
        }
    }

    private synchronized void remove(java.util.function.Predicate<Handler> filter) {
        List<Handler> next = new ArrayList<>(handlers);
        if (next.removeIf(filter)) {
            handlers = List.copyOf(next);
        }
    }

    private record Handler(
            String pluginId, Class<?> type, Priority priority, long sequence, Consumer<Object> consumer) {}
}
