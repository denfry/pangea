package io.github.denfry.pangea.api.data;

import java.util.Optional;

/**
 * Typed persistent storage attached to a game object. Stored with the object itself (Paper's
 * persistent data container, Fabric data attachments), not in a plugin file.
 *
 * <p>Data written on one platform family does not migrate when a world moves to another family.
 */
public interface PersistentData {

    /**
     * @return the stored value, or empty if absent
     * @throws IllegalStateException if the stored value does not match the key's type (for example
     *     after a plugin changed a key's type without migrating)
     */
    <T> Optional<T> get(DataKey<T> key);

    <T> void set(DataKey<T> key, T value);

    void remove(DataKey<?> key);
}
