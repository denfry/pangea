package io.github.denfry.pangea.runtime;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import io.github.denfry.pangea.api.Environment;
import java.io.Reader;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Contents of {@code pangea-plugin.json}:
 *
 * <pre>{@code
 * {
 *   "id": "homes",
 *   "version": "1.0.0",
 *   "api": "0.1",
 *   "entrypoints": { "server": "com.example.homes.Homes", "proxy": "com.example.homes.HomesProxy" }
 * }
 * }</pre>
 *
 * At least one entrypoint is required; a plugin only loads in the environments it has one for.
 *
 * @param entrypoints entrypoint class names by environment
 */
public record PluginDescriptor(String id, String version, ApiVersion api, Map<Environment, String> entrypoints) {

    public PluginDescriptor {
        entrypoints = Map.copyOf(entrypoints);
    }

    /** The entrypoint class for an environment, if the plugin runs there. */
    public Optional<String> entrypoint(Environment environment) {
        return Optional.ofNullable(entrypoints.get(environment));
    }

    public static final String FILE_NAME = "pangea-plugin.json";

    private static final Pattern ID = Pattern.compile("[a-z0-9_-]{1,64}");
    private static final Pattern CLASS_NAME =
            Pattern.compile("[\\p{javaJavaIdentifierStart}][\\p{javaJavaIdentifierPart}]*(\\.[\\p{javaJavaIdentifierStart}][\\p{javaJavaIdentifierPart}]*)*");

    public static PluginDescriptor parse(Reader reader) throws InvalidPluginException {
        JsonObject root;
        try {
            JsonElement element = JsonParser.parseReader(reader);
            if (!element.isJsonObject()) {
                throw new InvalidPluginException(FILE_NAME + " must contain a JSON object");
            }
            root = element.getAsJsonObject();
        } catch (JsonParseException e) {
            throw new InvalidPluginException(FILE_NAME + " is not valid JSON: " + e.getMessage(), e);
        }

        String id = requireString(root, "id");
        if (!ID.matcher(id).matches()) {
            throw new InvalidPluginException("Plugin id '" + id + "' must match [a-z0-9_-]{1,64}");
        }
        if (id.equals("pangea")) {
            throw new InvalidPluginException("Plugin id 'pangea' is reserved for the runtime");
        }
        String version = requireString(root, "version");

        ApiVersion api;
        try {
            api = ApiVersion.parse(requireString(root, "api"));
        } catch (IllegalArgumentException e) {
            throw new InvalidPluginException(id + ": " + e.getMessage(), e);
        }

        JsonElement entrypoints = root.get("entrypoints");
        if (entrypoints == null || !entrypoints.isJsonObject()) {
            throw new InvalidPluginException(id + ": missing object 'entrypoints'");
        }
        JsonObject entrypointObject = entrypoints.getAsJsonObject();
        Map<Environment, String> classes = new EnumMap<>(Environment.class);
        for (Environment environment : Environment.values()) {
            String key = environment.name().toLowerCase(Locale.ROOT);
            if (entrypointObject.has(key)) {
                String className = requireString(entrypointObject, key);
                if (!CLASS_NAME.matcher(className).matches()) {
                    throw new InvalidPluginException(id + ": " + key + " entrypoint is not a class name: " + className);
                }
                classes.put(environment, className);
            }
        }
        for (String key : entrypointObject.keySet()) {
            if (!key.equals("server") && !key.equals("proxy")) {
                throw new InvalidPluginException(id + ": unknown entrypoint '" + key + "' (expected server or proxy)");
            }
        }
        if (classes.isEmpty()) {
            throw new InvalidPluginException(id + ": 'entrypoints' needs a server or a proxy entrypoint");
        }
        return new PluginDescriptor(id, version, api, classes);
    }

    private static String requireString(JsonObject object, String field) throws InvalidPluginException {
        JsonElement value = object.get(field);
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()
                || value.getAsString().isBlank()) {
            throw new InvalidPluginException(FILE_NAME + ": missing or empty string '" + field + "'");
        }
        return value.getAsString();
    }
}
