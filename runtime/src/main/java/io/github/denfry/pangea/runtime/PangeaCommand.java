package io.github.denfry.pangea.runtime;

import io.github.denfry.pangea.api.command.CommandNode;
import io.github.denfry.pangea.api.command.Permission;
import io.github.denfry.pangea.runtime.command.CommandRegistry;
import java.util.Locale;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

/** {@code /pangea plugins} and {@code /pangea commands}: what Pangea loaded, for admins. */
final class PangeaCommand {

    static final Permission ADMIN = Permission.operators("pangea.admin");

    private PangeaCommand() {}

    static CommandNode.Literal create(PangeaRuntime runtime) {
        return CommandNode.literal("pangea")
                .description("Show Pangea plugins and commands")
                .permission(ADMIN)
                .executes(ctx -> ctx.source().sendMessage(Component.text(
                        "Pangea API " + ApiVersion.CURRENT + " on " + runtime.platform().info().name()
                                + ". Use /pangea plugins or /pangea commands.")))
                .then(CommandNode.literal("plugins").executes(ctx -> {
                    var source = ctx.source();
                    source.sendMessage(Component.text("Pangea plugins (" + runtime.plugins().size() + "):"));
                    for (LoadedPlugin plugin : runtime.plugins()) {
                        LoadedPlugin.State state = plugin.state();
                        NamedTextColor color = state == LoadedPlugin.State.ENABLED ? NamedTextColor.GREEN : NamedTextColor.RED;
                        source.sendMessage(Component.text(" " + plugin.descriptor().id() + " " + plugin.descriptor().version() + " ")
                                .append(Component.text(state.name().toLowerCase(Locale.ROOT), color)));
                    }
                }))
                .then(CommandNode.literal("commands").executes(ctx -> {
                    for (CommandRegistry.Registered registered : runtime.commands().all()) {
                        CommandNode.Literal node = registered.node();
                        String permission = node.permission().map(p -> " [" + p.node() + "]").orElse("");
                        ctx.source().sendMessage(Component.text(" /" + node.name(), NamedTextColor.AQUA)
                                .append(Component.text(" (" + registered.pluginId() + ")" + permission, NamedTextColor.GRAY))
                                .append(Component.text(node.description().map(d -> " - " + d).orElse(""))));
                    }
                }))
                .build();
    }
}
