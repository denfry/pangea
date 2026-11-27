package io.github.denfry.pangea.runtime.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.mojang.brigadier.tree.LiteralCommandNode;
import io.github.denfry.pangea.api.command.ArgumentType;
import io.github.denfry.pangea.api.command.CommandContext;
import io.github.denfry.pangea.api.command.CommandException;
import io.github.denfry.pangea.api.command.CommandExecutor;
import io.github.denfry.pangea.api.command.CommandNode;
import io.github.denfry.pangea.api.command.CommandSource;
import io.github.denfry.pangea.api.command.Permission;
import io.github.denfry.pangea.api.command.SuggestionProvider;
import io.github.denfry.pangea.runtime.ErrorReporter;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.function.Predicate;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

/**
 * Turns Pangea command trees into Brigadier nodes for a platform whose command source type is
 * {@code S}. Every node is gated by "plugin enabled and permission granted"; executors and
 * suggestion providers never let an exception escape into the platform.
 */
public final class BrigadierCompiler<S> {

    /** How the runtime sees a platform command source. */
    public interface SourceBridge<S> {
        CommandSource wrap(S source);

        boolean hasPermission(S source, Permission permission);
    }

    private static final Component INTERNAL_ERROR =
            Component.text("An internal error occurred while running this command. It has been logged.",
                    NamedTextColor.RED);

    private final SourceBridge<S> bridge;
    private final Predicate<String> pluginEnabled;
    private final ErrorReporter errors;

    public BrigadierCompiler(SourceBridge<S> bridge, Predicate<String> pluginEnabled, ErrorReporter errors) {
        this.bridge = Objects.requireNonNull(bridge, "bridge");
        this.pluginEnabled = Objects.requireNonNull(pluginEnabled, "pluginEnabled");
        this.errors = Objects.requireNonNull(errors, "errors");
    }

    public LiteralCommandNode<S> compile(CommandRegistry.Registered registered) {
        String pluginId = registered.pluginId();
        CommandNode.Literal root = registered.node();
        LiteralArgumentBuilder<S> builder = LiteralArgumentBuilder.literal(root.name());
        configure(builder, root, pluginId, "/" + root.name());
        return builder.build();
    }

    private void configure(ArgumentBuilder<S, ?> builder, CommandNode node, String pluginId, String path) {
        Permission permission = node.permission().orElse(null);
        builder.requires(source -> pluginEnabled.test(pluginId)
                && (permission == null || bridge.hasPermission(source, permission)));
        node.executor().ifPresent(executor -> builder.executes(ctx -> execute(executor, ctx, pluginId, path)));
        for (CommandNode child : node.children()) {
            builder.then(compileChild(child, pluginId, path));
        }
    }

    private ArgumentBuilder<S, ?> compileChild(CommandNode node, String pluginId, String parentPath) {
        String path = parentPath + " " + (node instanceof CommandNode.Argument<?> ? "<" + node.name() + ">" : node.name());
        ArgumentBuilder<S, ?> builder = switch (node) {
            case CommandNode.Literal literal -> LiteralArgumentBuilder.<S>literal(literal.name());
            case CommandNode.Argument<?> argument -> argumentBuilder(argument, pluginId, path);
        };
        configure(builder, node, pluginId, path);
        return builder;
    }

    private RequiredArgumentBuilder<S, ?> argumentBuilder(
            CommandNode.Argument<?> argument, String pluginId, String path) {
        RequiredArgumentBuilder<S, ?> builder = switch (argument.type()) {
            case ArgumentType.Word _ -> RequiredArgumentBuilder.<S, String>argument(argument.name(), StringArgumentType.word());
            case ArgumentType.QuotableString _ ->
                    RequiredArgumentBuilder.<S, String>argument(argument.name(), StringArgumentType.string());
            case ArgumentType.GreedyString _ ->
                    RequiredArgumentBuilder.<S, String>argument(argument.name(), StringArgumentType.greedyString());
            case ArgumentType.IntegerRange r ->
                    RequiredArgumentBuilder.<S, Integer>argument(argument.name(), IntegerArgumentType.integer(r.min(), r.max()));
        };
        argument.suggestions().ifPresent(provider ->
                builder.suggests((ctx, suggestions) -> suggest(provider, ctx.getSource(), suggestions, pluginId, path)));
        return builder;
    }

    private int execute(CommandExecutor executor, com.mojang.brigadier.context.CommandContext<S> ctx,
            String pluginId, String path) {
        CommandSource source = bridge.wrap(ctx.getSource());
        try {
            executor.execute(new Context<>(source, ctx));
            return 1;
        } catch (CommandException e) {
            source.sendMessage(e.feedback());
            return 0;
        } catch (RuntimeException | LinkageError e) {
            errors.report(pluginId, "command " + path, e);
            source.sendMessage(INTERNAL_ERROR);
            return 0;
        }
    }

    private CompletableFuture<Suggestions> suggest(SuggestionProvider provider, S source,
            SuggestionsBuilder suggestions, String pluginId, String path) {
        try {
            String typed = suggestions.getRemainingLowerCase();
            for (String candidate : provider.suggest(bridge.wrap(source))) {
                if (candidate.toLowerCase(Locale.ROOT).startsWith(typed)) {
                    suggestions.suggest(candidate);
                }
            }
        } catch (RuntimeException | LinkageError e) {
            errors.report(pluginId, "suggestions for " + path, e);
        }
        return suggestions.buildFuture();
    }

    private record Context<S>(CommandSource source, com.mojang.brigadier.context.CommandContext<S> brigadier)
            implements CommandContext {

        @Override
        public <T> T argument(String name, Class<T> type) {
            return brigadier.getArgument(name, type);
        }
    }
}
