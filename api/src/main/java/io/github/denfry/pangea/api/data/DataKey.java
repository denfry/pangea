package io.github.denfry.pangea.api.data;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Names a persistent value. Obtain keys from {@code PluginContext#dataKey}, which sets
 * {@code namespace} to the plugin id so plugins cannot overwrite each other's data.
 */
public record DataKey<T>(String namespace, String name, DataType<T> type) {

    private static final Pattern PART = Pattern.compile("[a-z0-9_.-]+");

    public DataKey {
        Objects.requireNonNull(type, "type");
        if (namespace == null || !PART.matcher(namespace).matches()) {
            throw new IllegalArgumentException("Invalid namespace: " + namespace);
        }
        if (name == null || !PART.matcher(name).matches()) {
            throw new IllegalArgumentException("Invalid key name (use [a-z0-9_.-]): " + name);
        }
    }

    /** {@code namespace:name}. */
    public String id() {
        return namespace + ':' + name;
    }
}
