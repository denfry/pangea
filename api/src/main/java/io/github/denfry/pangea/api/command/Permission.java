package io.github.denfry.pangea.api.command;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * A permission node with its default for players the permission backend has no explicit value for.
 *
 * @param node lowercase dotted node with at least two parts, for example {@code homes.use}
 */
public record Permission(String node, Default fallback) {

    private static final Pattern NODE = Pattern.compile("[a-z0-9_-]+(\\.[a-z0-9_-]+)+");

    public Permission {
        Objects.requireNonNull(fallback, "fallback");
        if (node == null || !NODE.matcher(node).matches()) {
            throw new IllegalArgumentException("Invalid permission node (e.g. 'plugin.action'): " + node);
        }
    }

    public static Permission everyone(String node) {
        return new Permission(node, Default.EVERYONE);
    }

    public static Permission operators(String node) {
        return new Permission(node, Default.OPERATORS);
    }

    public enum Default {
        EVERYONE,
        OPERATORS,
        NOBODY
    }
}
