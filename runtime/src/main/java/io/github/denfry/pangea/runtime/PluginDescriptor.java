package io.github.denfry.pangea.runtime;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.regex.Pattern;

/**
 * Contents of {@code pangea-plugin.json}:
 *
 * <pre>{@code
 * {
 *   "id": "homes",
 *   "version": "1.0.0",
 *   "api": "0.1",
 *   "entrypoints": { "server": "com.example.homes.Homes" }
 * }
 * }</pre>
 */
public record PluginDescriptor(String id, String version, ApiVersion api, String serverEntrypoint) {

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
        String server = requireString(entrypoints.getAsJsonObject(), "server");
        if (!CLASS_NAME.matcher(server).matches()) {
            throw new InvalidPluginException(id + ": entrypoint is not a class name: " + server);
        }
        return new PluginDescriptor(id, version, api, server);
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
