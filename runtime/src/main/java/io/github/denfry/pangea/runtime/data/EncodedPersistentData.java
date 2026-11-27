package io.github.denfry.pangea.runtime.data;

import io.github.denfry.pangea.api.data.DataKey;
import io.github.denfry.pangea.api.data.PersistentData;
import java.util.Objects;
import java.util.Optional;

/** {@link PersistentData} over a platform's string storage, using {@link DataCodec}. */
public final class EncodedPersistentData implements PersistentData {

    /** The platform side: Paper's persistent data container, Fabric's data attachments. */
    public interface Store {
        Optional<String> get(String id);

        void put(String id, String encoded);

        void remove(String id);
    }

    private final Store store;

    public EncodedPersistentData(Store store) {
        this.store = Objects.requireNonNull(store, "store");
    }

    @Override
    public <T> Optional<T> get(DataKey<T> key) {
        return store.get(key.id()).map(text -> DataCodec.decode(key.type(), text));
    }

    @Override
    public <T> void set(DataKey<T> key, T value) {
        store.put(key.id(), DataCodec.encode(key.type(), value));
    }

    @Override
    public void remove(DataKey<?> key) {
        store.remove(key.id());
    }
}
