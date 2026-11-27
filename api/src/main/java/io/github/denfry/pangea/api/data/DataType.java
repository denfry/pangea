package io.github.denfry.pangea.api.data;

import io.github.denfry.pangea.api.world.Location;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Describes the shape of a persistent value. The runtime turns it into the same encoding on every
 * platform, so a value written by one Pangea plugin version reads back on another.
 *
 * <p>Build types with the static factories, for example
 * {@code DataType.mapOf(DataType.location())} for named locations.
 */
public sealed interface DataType<T> {

    static DataType<String> string() {
        return Scalar.STRING;
    }

    static DataType<Integer> integer() {
        return Scalar.INTEGER;
    }

    static DataType<Long> longInteger() {
        return Scalar.LONG;
    }

    static DataType<Double> decimal() {
        return Scalar.DOUBLE;
    }

    static DataType<Boolean> bool() {
        return Scalar.BOOLEAN;
    }

    static DataType<Location> location() {
        return Scalar.LOCATION;
    }

    /** A map with string keys. Iteration order is preserved. */
    static <V> DataType<Map<String, V>> mapOf(DataType<V> values) {
        return new MapOf<>(values);
    }

    static <E> DataType<List<E>> listOf(DataType<E> elements) {
        return new ListOf<>(elements);
    }

    /** A scalar type. */
    record Scalar<T>(String name, Class<T> javaType) implements DataType<T> {
        static final Scalar<String> STRING = new Scalar<>("string", String.class);
        static final Scalar<Integer> INTEGER = new Scalar<>("integer", Integer.class);
        static final Scalar<Long> LONG = new Scalar<>("long", Long.class);
        static final Scalar<Double> DOUBLE = new Scalar<>("double", Double.class);
        static final Scalar<Boolean> BOOLEAN = new Scalar<>("boolean", Boolean.class);
        static final Scalar<Location> LOCATION = new Scalar<>("location", Location.class);

        public Scalar {
            Objects.requireNonNull(name, "name");
            Objects.requireNonNull(javaType, "javaType");
            // Only the scalars above exist; the encoding on every platform depends on that.
            Class<?> expected = switch (name) {
                case "string" -> String.class;
                case "integer" -> Integer.class;
                case "long" -> Long.class;
                case "double" -> Double.class;
                case "boolean" -> Boolean.class;
                case "location" -> Location.class;
                default -> throw new IllegalArgumentException("Unknown scalar type: " + name);
            };
            if (expected != javaType) {
                throw new IllegalArgumentException("Scalar " + name + " must be " + expected.getName());
            }
        }
    }

    record MapOf<V>(DataType<V> values) implements DataType<Map<String, V>> {
        public MapOf {
            Objects.requireNonNull(values, "values");
        }
    }

    record ListOf<E>(DataType<E> elements) implements DataType<List<E>> {
        public ListOf {
            Objects.requireNonNull(elements, "elements");
        }
    }
}
