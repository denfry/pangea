package io.github.denfry.pangea.api.command;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * An immutable command tree. Build one with {@link #literal(String)} and {@link #argument}:
 *
 * <pre>{@code
 * CommandNode.literal("home")
 *     .description("Teleport to one of your homes")
 *     .permission(Permission.everyone("homes.use"))
 *     .then(CommandNode.argument("name", ArgumentType.word())
 *         .suggests(source -> homeNames(source))
 *         .executes(ctx -> teleportHome(ctx)));
 * }</pre>
 *
 * A node's permission applies to it and everything below it; children can add stricter ones.
 */
public sealed interface CommandNode {

    Pattern LITERAL_NAME = Pattern.compile("[a-z0-9_-]+");
    Pattern ARGUMENT_NAME = Pattern.compile("[a-z0-9_]+");

    String name();

    Optional<Permission> permission();

    Optional<CommandExecutor> executor();

    List<CommandNode> children();

    static LiteralBuilder literal(String name) {
        return new LiteralBuilder(name);
    }

    static <T> ArgumentBuilder<T> argument(String name, ArgumentType<T> type) {
        return new ArgumentBuilder<>(name, type);
    }

    record Literal(
            String name,
            Optional<String> description,
            Optional<Permission> permission,
            Optional<CommandExecutor> executor,
            List<CommandNode> children)
            implements CommandNode {

        public Literal {
            if (name == null || !LITERAL_NAME.matcher(name).matches()) {
                throw new IllegalArgumentException("Invalid literal (use [a-z0-9_-]): " + name);
            }
            Objects.requireNonNull(description, "description");
            Objects.requireNonNull(permission, "permission");
            Objects.requireNonNull(executor, "executor");
            children = List.copyOf(children);
            requireReachableExecutor(name, executor, children);
        }
    }

    record Argument<T>(
            String name,
            ArgumentType<T> type,
            Optional<SuggestionProvider> suggestions,
            Optional<Permission> permission,
            Optional<CommandExecutor> executor,
            List<CommandNode> children)
            implements CommandNode {

        public Argument {
            if (name == null || !ARGUMENT_NAME.matcher(name).matches()) {
                throw new IllegalArgumentException("Invalid argument name (use [a-z0-9_]): " + name);
            }
            Objects.requireNonNull(type, "type");
            Objects.requireNonNull(suggestions, "suggestions");
            Objects.requireNonNull(permission, "permission");
            Objects.requireNonNull(executor, "executor");
            children = List.copyOf(children);
            if (type instanceof ArgumentType.GreedyString && !children.isEmpty()) {
                throw new IllegalArgumentException("A greedy string argument must be last: " + name);
            }
            requireReachableExecutor(name, executor, children);
        }
    }

    private static void requireReachableExecutor(
            String name, Optional<CommandExecutor> executor, List<CommandNode> children) {
        if (executor.isEmpty() && children.isEmpty()) {
            throw new IllegalArgumentException("Node '" + name + "' has neither an executor nor children");
        }
    }

    /** Shared builder state. */
    abstract sealed class Builder<B extends Builder<B>> permits LiteralBuilder, ArgumentBuilder {
        final String name;
        Permission permission;
        CommandExecutor executor;
        final List<Builder<?>> children = new ArrayList<>();

        Builder(String name) {
            this.name = name;
        }

        abstract B self();

        public B permission(Permission permission) {
            this.permission = Objects.requireNonNull(permission, "permission");
            return self();
        }

        public B executes(CommandExecutor executor) {
            this.executor = Objects.requireNonNull(executor, "executor");
            return self();
        }

        public B then(Builder<?> child) {
            children.add(Objects.requireNonNull(child, "child"));
            return self();
        }

        public abstract CommandNode build();

        List<CommandNode> buildChildren() {
            return children.stream().map(Builder::build).toList();
        }
    }

    final class LiteralBuilder extends Builder<LiteralBuilder> {
        private String description;

        LiteralBuilder(String name) {
            super(name);
        }

        @Override
        LiteralBuilder self() {
            return this;
        }

        /** One line shown in {@code /pangea commands} and help. */
        public LiteralBuilder description(String description) {
            this.description = Objects.requireNonNull(description, "description");
            return this;
        }

        @Override
        public Literal build() {
            return new Literal(
                    name,
                    Optional.ofNullable(description),
                    Optional.ofNullable(permission),
                    Optional.ofNullable(executor),
                    buildChildren());
        }
    }

    final class ArgumentBuilder<T> extends Builder<ArgumentBuilder<T>> {
        private final ArgumentType<T> type;
        private SuggestionProvider suggestions;

        ArgumentBuilder(String name, ArgumentType<T> type) {
            super(name);
            this.type = Objects.requireNonNull(type, "type");
        }

        @Override
        ArgumentBuilder<T> self() {
            return this;
        }

        public ArgumentBuilder<T> suggests(SuggestionProvider suggestions) {
            this.suggestions = Objects.requireNonNull(suggestions, "suggestions");
            return this;
        }

        @Override
        public Argument<T> build() {
            return new Argument<>(
                    name,
                    type,
                    Optional.ofNullable(suggestions),
                    Optional.ofNullable(permission),
                    Optional.ofNullable(executor),
                    buildChildren());
        }
    }
}
