package io.github.denfry.pangea.runtime.data;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import io.github.denfry.pangea.api.data.DataType;
import io.github.denfry.pangea.api.world.Location;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Encodes values described by a {@link DataType} as JSON text. Every platform stores this same
 * text, so the format is part of Pangea's compatibility contract: change it only with a migration.
 */
public final class DataCodec {

    private DataCodec() {}

    public static <T> String encode(DataType<T> type, T value) {
        return encodeElement(type, value).toString();
    }

    /** @throws IllegalStateException if the text does not match the type */
    public static <T> T decode(DataType<T> type, String text) {
        try {
            return decodeElement(type, JsonParser.parseString(text));
        } catch (JsonParseException | IllegalStateException | ClassCastException | UnsupportedOperationException
                | NumberFormatException | ArithmeticException | NullPointerException e) {
            // Gson reports shape mismatches through several unchecked exceptions (a missing field
            // surfaces as NullPointerException); all of them mean "stored data has another shape".
            throw new IllegalStateException("Stored value does not match " + describe(type) + ": " + text, e);
        }
    }

    private static <T> JsonElement encodeElement(DataType<T> type, T value) {
        if (value == null) {
            throw new IllegalArgumentException("Null values are not stored; remove the key instead");
        }
        return switch (type) {
            case DataType.Scalar<T> scalar -> encodeScalar(scalar, value);
            case DataType.MapOf<?> map -> encodeMap(map, (Map<?, ?>) value);
            case DataType.ListOf<?> list -> encodeList(list, (List<?>) value);
        };
    }

    private static JsonElement encodeScalar(DataType.Scalar<?> scalar, Object value) {
        return switch (scalar.name()) {
            case "string" -> new JsonPrimitive((String) value);
            case "integer", "long" -> new JsonPrimitive((Number) value);
            case "double" -> {
                double d = (Double) value;
                if (!Double.isFinite(d)) {
                    throw new IllegalArgumentException("Only finite doubles can be stored: " + d);
                }
                yield new JsonPrimitive(d);
            }
            case "boolean" -> new JsonPrimitive((Boolean) value);
            case "location" -> {
                Location l = (Location) value;
                JsonObject o = new JsonObject();
                o.addProperty("world", l.world());
                o.addProperty("x", l.x());
                o.addProperty("y", l.y());
                o.addProperty("z", l.z());
                o.addProperty("yaw", l.yaw());
                o.addProperty("pitch", l.pitch());
                yield o;
            }
            default -> throw new IllegalArgumentException("Unknown scalar: " + scalar.name());
        };
    }

    @SuppressWarnings("unchecked")
    private static <V> JsonElement encodeMap(DataType.MapOf<V> type, Map<?, ?> map) {
        JsonObject o = new JsonObject();
        for (Map.Entry<?, ?> e : map.entrySet()) {
            if (!(e.getKey() instanceof String key)) {
                throw new IllegalArgumentException("Map keys must be strings");
            }
            o.add(key, encodeElement(type.values(), (V) e.getValue()));
        }
        return o;
    }

    @SuppressWarnings("unchecked")
    private static <E> JsonElement encodeList(DataType.ListOf<E> type, List<?> list) {
        JsonArray a = new JsonArray();
        for (Object element : list) {
            a.add(encodeElement(type.elements(), (E) element));
        }
        return a;
    }

    @SuppressWarnings("unchecked")
    private static <T> T decodeElement(DataType<T> type, JsonElement json) {
        return switch (type) {
            case DataType.Scalar<T> scalar -> scalar.javaType().cast(decodeScalar(scalar, json));
            case DataType.MapOf<?> map -> (T) decodeMap(map, json);
            case DataType.ListOf<?> list -> (T) decodeList(list, json);
        };
    }

    private static Object decodeScalar(DataType.Scalar<?> scalar, JsonElement json) {
        return switch (scalar.name()) {
            case "string" -> requirePrimitive(json).getAsString();
            case "integer" -> Math.toIntExact(requirePrimitive(json).getAsLong());
            case "long" -> requirePrimitive(json).getAsLong();
            case "double" -> requirePrimitive(json).getAsDouble();
            case "boolean" -> {
                JsonPrimitive p = requirePrimitive(json);
                if (!p.isBoolean()) {
                    throw new IllegalStateException("Not a boolean");
                }
                yield p.getAsBoolean();
            }
            case "location" -> {
                JsonObject o = json.getAsJsonObject();
                yield new Location(o.get("world").getAsString(), o.get("x").getAsDouble(), o.get("y").getAsDouble(),
                        o.get("z").getAsDouble(), o.get("yaw").getAsFloat(), o.get("pitch").getAsFloat());
            }
            default -> throw new IllegalArgumentException("Unknown scalar: " + scalar.name());
        };
    }

    private static <V> Map<String, V> decodeMap(DataType.MapOf<V> type, JsonElement json) {
        Map<String, V> result = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> e : json.getAsJsonObject().entrySet()) {
            result.put(e.getKey(), decodeElement(type.values(), e.getValue()));
        }
        return Collections.unmodifiableMap(result);
    }

    private static <E> List<E> decodeList(DataType.ListOf<E> type, JsonElement json) {
        List<E> result = new ArrayList<>();
        for (JsonElement element : json.getAsJsonArray()) {
            result.add(decodeElement(type.elements(), element));
        }
        return Collections.unmodifiableList(result);
    }

    private static JsonPrimitive requirePrimitive(JsonElement json) {
        if (!json.isJsonPrimitive()) {
            throw new IllegalStateException("Expected a primitive, got " + json);
        }
        return json.getAsJsonPrimitive();
    }

    private static String describe(DataType<?> type) {
        return switch (type) {
            case DataType.Scalar<?> s -> s.name();
            case DataType.MapOf<?> m -> "map of " + describe(m.values());
            case DataType.ListOf<?> l -> "list of " + describe(l.elements());
        };
    }
}
