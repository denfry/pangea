package io.github.denfry.pangea.runtime.command;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.denfry.pangea.api.command.ArgumentType;
import io.github.denfry.pangea.api.command.CommandException;
import io.github.denfry.pangea.api.command.CommandNode;
import io.github.denfry.pangea.api.command.CommandSource;
import io.github.denfry.pangea.api.command.Permission;
import io.github.denfry.pangea.api.world.ServerPlayer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class BrigadierCompilerTest {

    /** A platform command source as the test platform sees it. */
    static final class FakeSource implements CommandSource {
        final Set<String> permissions = new HashSet<>();
        final List<String> messages = new ArrayList<>();

        @Override
        public Optional<ServerPlayer> player() {
            return Optional.empty();
        }

        @Override
        public boolean hasPermission(String node) {
            return permissions.contains(node);
        }

        @Override
        public void sendMessage(Component message) {
            messages.add(PlainTextComponentSerializer.plainText().serialize(message));
        }
    }

    private final Set<String> enabled = new HashSet<>(Set.of("homes"));
    private final List<String> reported = new ArrayList<>();
    private final CommandDispatcher<FakeSource> dispatcher = new CommandDispatcher<>();
    private final List<String> executed = new ArrayList<>();
    private FakeSource source;

    @BeforeEach
    void setUp() {
        BrigadierCompiler<FakeSource> compiler = new BrigadierCompiler<>(
                new BrigadierCompiler.SourceBridge<>() {
                    @Override
                    public CommandSource wrap(FakeSource s) {
                        return s;
                    }

                    @Override
                    public boolean hasPermission(FakeSource s, Permission permission) {
                        return s.hasPermission(permission.node());
                    }
                },
                enabled::contains,
                (plugin, activity, error) -> reported.add(plugin + ": " + activity));

        CommandNode.Literal home = CommandNode.literal("home")
                .permission(Permission.everyone("homes.use"))
                .then(CommandNode.argument("name", ArgumentType.word())
                        .suggests(s -> List.of("base", "Barn", "mine"))
                        .executes(ctx -> {
                            String name = ctx.argument("name", String.class);
                            if (name.equals("missing")) {
                                throw new CommandException(Component.text("No home called " + name));
                            }
                            if (name.equals("bug")) {
                                throw new IllegalStateException("plugin bug");
                            }
                            executed.add(name);
                        }))
                .then(CommandNode.literal("admin")
                        .permission(Permission.operators("homes.admin"))
                        .executes(ctx -> executed.add("admin")))
                .build();
        dispatcher.getRoot().addChild(compiler.compile(new CommandRegistry.Registered("homes", home)));

        source = new FakeSource();
        source.permissions.add("homes.use");
    }

    @Test
    void executesWithParsedArguments() throws CommandSyntaxException {
        dispatcher.execute("home base", source);
        assertEquals(List.of("base"), executed);
    }

    @Test
    void commandExceptionBecomesFeedbackNotALogEntry() throws CommandSyntaxException {
        assertEquals(0, dispatcher.execute("home missing", source));
        assertEquals(List.of("No home called missing"), source.messages);
        assertTrue(reported.isEmpty());
    }

    @Test
    void pluginBugsAreAttributedAndNeverEscape() throws CommandSyntaxException {
        assertEquals(0, dispatcher.execute("home bug", source));
        assertEquals(List.of("homes: command /home <name>"), reported);
        assertTrue(source.messages.getFirst().startsWith("An internal error occurred"));
    }

    @Test
    void permissionsGateNodesIncludingChildren() {
        FakeSource stranger = new FakeSource();
        assertThrows(CommandSyntaxException.class, () -> dispatcher.execute("home base", stranger));
        assertThrows(CommandSyntaxException.class, () -> dispatcher.execute("home admin", source));
    }

    @Test
    void disabledPluginsLoseTheirCommandsWithoutUnregistering() {
        enabled.remove("homes");
        assertThrows(CommandSyntaxException.class, () -> dispatcher.execute("home base", source));
    }

    @Test
    void suggestionsAreFilteredByTypedPrefixIgnoringCase() {
        var parse = dispatcher.parse("home b", source);
        var suggestions = dispatcher.getCompletionSuggestions(parse).join().getList().stream()
                .map(s -> s.getText()).toList();
        assertEquals(List.of("Barn", "base"), suggestions.stream().sorted().toList());
    }
}
