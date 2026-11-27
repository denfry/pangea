package io.github.denfry.pangea.api.event;

import java.util.function.Consumer;

/** Event subscription. Handlers are removed automatically when the owning plugin is disabled. */
public interface Events {

    /** Subscribes with {@link Priority#NORMAL}. */
    default <E extends Event> Subscription on(Class<E> type, Consumer<? super E> handler) {
        return on(type, Priority.NORMAL, handler);
    }

    /**
     * Handlers run in ascending priority order; within one priority, in subscription order. An
     * exception thrown by a handler is logged with the plugin id and does not stop other handlers.
     */
    <E extends Event> Subscription on(Class<E> type, Priority priority, Consumer<? super E> handler);

    enum Priority {
        LOWEST,
        LOW,
        NORMAL,
        HIGH,
        HIGHEST,
        /** Observe only: the outcome is final. */
        MONITOR
    }

    interface Subscription {
        void unsubscribe();
    }
}
