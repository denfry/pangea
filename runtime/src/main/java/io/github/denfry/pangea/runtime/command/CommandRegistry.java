package io.github.denfry.pangea.runtime.command;

import io.github.denfry.pangea.api.command.CommandNode;
import io.github.denfry.pangea.api.command.Permission;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Every command registered by a Pangea plugin. Commands are registered once and never removed:
 * a disabled plugin's commands are hidden by their {@code requires} predicate instead, which works
 * the same on every platform and needs no dispatcher internals.
 */
public final class CommandRegistry {

    public record Registered(String pluginId, CommandNode.Literal node) {}

    private final Map<String, Registered> byName = new LinkedHashMap<>();
    private final List<Runnable> listeners = new ArrayList<>();

    /** @throws IllegalStateException if the name is taken */
    public void register(String pluginId, CommandNode.Literal node) {
        Objects.requireNonNull(pluginId, "pluginId");
        Objects.requireNonNull(node, "node");
        List<Runnable> toNotify;
        synchronized (this) {
            Registered existing = byName.get(node.name());
            if (existing != null) {
                throw new IllegalStateException("Command /" + node.name() + " is already registered by "
                        + existing.pluginId());
            }
            byName.put(node.name(), new Registered(pluginId, node));
            toNotify = List.copyOf(listeners);
        }
        toNotify.forEach(Runnable::run);
    }

    public synchronized List<Registered> all() {
        return List.copyOf(byName.values());
    }

    /** Every permission declared anywhere in the registered trees. */
    public synchronized Set<Permission> permissions() {
        Set<Permission> result = new LinkedHashSet<>();
        for (Registered registered : byName.values()) {
            collect(registered.node(), result);
        }
        return result;
    }

    /** Runs after each registration, outside the registry lock. */
    public synchronized void onChange(Runnable listener) {
        listeners.add(Objects.requireNonNull(listener, "listener"));
    }

    private static void collect(CommandNode node, Set<Permission> into) {
        node.permission().ifPresent(into::add);
        node.children().forEach(child -> collect(child, into));
    }
}
