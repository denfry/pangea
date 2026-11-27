package io.github.denfry.pangea.runtime.event;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.denfry.pangea.api.event.Event;
import io.github.denfry.pangea.api.event.Events.Priority;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class EventBusTest {

    interface Ping extends Event {}

    record PingImpl() implements Ping {}

    private final List<String> reported = new ArrayList<>();
    private final EventBus bus = new EventBus((plugin, activity, error) -> reported.add(plugin + ":" + activity));

    @Test
    void runsHandlersByPriorityThenSubscriptionOrder() {
        List<String> calls = new ArrayList<>();
        bus.subscribe("a", Ping.class, Priority.HIGH, e -> calls.add("high"));
        bus.subscribe("a", Ping.class, Priority.LOW, e -> calls.add("low-1"));
        bus.subscribe("b", Ping.class, Priority.LOW, e -> calls.add("low-2"));
        bus.subscribe("b", Ping.class, Priority.MONITOR, e -> calls.add("monitor"));

        bus.post(new PingImpl());

        assertEquals(List.of("low-1", "low-2", "high", "monitor"), calls);
    }

    @Test
    void aFailingHandlerIsReportedAndOthersStillRun() {
        List<String> calls = new ArrayList<>();
        bus.subscribe("broken", Ping.class, Priority.NORMAL, e -> {
            throw new IllegalStateException("boom");
        });
        bus.subscribe("fine", Ping.class, Priority.NORMAL, e -> calls.add("fine"));

        bus.post(new PingImpl());

        assertEquals(List.of("fine"), calls);
        assertEquals(List.of("broken:event Ping"), reported);
    }

    @Test
    void unsubscribeAllRemovesOnlyThatPlugin() {
        List<String> calls = new ArrayList<>();
        bus.subscribe("a", Ping.class, Priority.NORMAL, e -> calls.add("a"));
        bus.subscribe("b", Ping.class, Priority.NORMAL, e -> calls.add("b"));
        var single = bus.subscribe("b", Ping.class, Priority.NORMAL, e -> calls.add("b2"));

        bus.unsubscribeAll("a");
        single.unsubscribe();
        bus.post(new PingImpl());

        assertEquals(List.of("b"), calls);
    }
}
