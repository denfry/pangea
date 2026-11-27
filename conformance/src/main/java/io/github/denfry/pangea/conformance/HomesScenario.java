package io.github.denfry.pangea.conformance;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Exercises the homes example through a real client: commands, permissions, suggestions,
 * persistent data across a rejoin and a restart, the join event, and teleports within and
 * across dimensions. Every observation is what a vanilla client receives.
 */
final class HomesScenario {

    private static final Duration WAIT = Duration.ofSeconds(15);
    private static final String NETHER = "minecraft:the_nether";
    private static final String OVERWORLD = "minecraft:overworld";

    private final Conformance harness;
    /** A fresh offline player per run, so earlier runs leave no homes behind. */
    private final String name = "pg" + ThreadLocalRandom.current().nextInt(100_000, 1_000_000);
    private Bot bot;
    private double homeX;
    private double homeY;
    private double homeZ;

    HomesScenario(Conformance harness) {
        this.harness = harness;
    }

    void run() throws Exception {
        if (!harness.check("server starts with the Pangea runtime and the homes plugin", this::start)) {
            return;
        }
        if (!harness.check("a vanilla 26.3 client joins", this::join)) {
            return;
        }
        harness.check("/homes without homes explains how to add one", () ->
                commandExpect("homes", "No homes yet"));
        harness.check("/sethome stores the player's position", this::setHome);
        harness.check("/home teleports back to the stored position", this::teleportHome);
        harness.check("suggestions for /home offer stored home names", this::suggestions);
        harness.check("/homes lists stored homes", () -> commandExpect("homes", "Homes: base"));
        harness.check("a command whose permission the player lacks is refused", this::refusedWithoutPermission);
        harness.check("granting operator status unlocks an OPERATORS command", this::allowedAsOperator);
        harness.check("data and the join event survive a rejoin", this::rejoin);
        harness.check("data survives a server restart", this::restart);
        harness.check("/home crosses dimensions", this::crossDimension);
        harness.check("/delhome removes a home", this::deleteHome);
        harness.check("an unknown home is reported to the player", () ->
                commandExpect("home nowhere", "No home called 'nowhere'"));
        harness.check("no exception in the server log comes from Pangea", this::noExceptions);
        if (bot != null) {
            bot.close();
        }
    }

    private void start() throws Exception {
        harness.startServer();
        harness.server().awaitLine(0, line -> line.contains("homes") && line.contains("enabled"),
                Duration.ofSeconds(5), "homes plugin enabled line");
    }

    private void join() throws Exception {
        bot = harness.join(name);
        // Creative mode keeps the bot alive inside terrain and in mid-air, since it never moves on its own.
        ServerProcess server = harness.server();
        int mark = server.mark();
        server.console("gamemode creative " + name);
        server.awaitLine(mark, line -> line.contains(name) && line.toLowerCase(Locale.ROOT).contains("creative"),
                WAIT, "game mode change confirmation");
    }

    private void commandExpect(String command, String expected) throws Exception {
        bot.drain();
        bot.command(command);
        bot.awaitChat(text -> text.contains(expected), WAIT, "reply containing \"" + expected + "\" to /" + command);
    }

    private void setHome() throws Exception {
        // Odd coordinates, so a home that ignored the player's position could not pass by chance.
        homeX = bot.x() + 3.25;
        homeY = bot.y() + 4;
        homeZ = bot.z() - 2.75;
        place(OVERWORLD, homeX, homeY, homeZ, false);
        commandExpect("sethome base", "Home 'base' set.");
    }

    private void teleportHome() throws Exception {
        place(OVERWORLD, homeX, homeY + 8, homeZ, false);
        expectHomeTeleport("home base", OVERWORLD, homeX, homeY, homeZ, false);
    }

    /**
     * Puts the player somewhere through the console, as an admin would. Client-side movement is
     * subject to each platform's anti-cheat heuristics, which are not what these checks are about.
     */
    private void place(String dimension, double x, double y, double z, boolean crossesDimension) throws Exception {
        bot.drain();
        harness.server().console(String.format(Locale.ROOT, "execute in %s run tp %s %.3f %.3f %.3f",
                dimension, name, x, y, z));
        if (crossesDimension) {
            bot.await(Bot.Respawned.class, r -> r.dimension().equals(dimension), WAIT, "respawn into " + dimension + " (setup)");
        }
        bot.await(Bot.Moved.class, m -> near(m, x, y, z), WAIT,
                String.format(Locale.ROOT, "placement at %.2f %.2f %.2f (setup)", x, y, z));
    }

    /** Sends a /home command and waits for the teleport, the optional dimension change and the reply. */
    private void expectHomeTeleport(String command, String dimension, double x, double y, double z, boolean crossesDimension)
            throws Exception {
        bot.drain();
        bot.command(command);
        if (crossesDimension) {
            bot.await(Bot.Respawned.class, r -> r.dimension().equals(dimension), WAIT, "respawn into " + dimension);
        }
        bot.await(Bot.Moved.class, m -> near(m, x, y, z), WAIT,
                String.format(Locale.ROOT, "teleport to %.2f %.2f %.2f", x, y, z));
        bot.awaitChat(text -> text.contains("Welcome home."), WAIT, "\"Welcome home.\"");
        if (!bot.dimension().equals(dimension)) {
            throw new CheckFailed("ended in " + bot.dimension() + ", expected " + dimension);
        }
    }

    private static boolean near(Bot.Moved moved, double x, double y, double z) {
        return Math.abs(moved.x() - x) < 0.01 && Math.abs(moved.y() - y) < 0.01 && Math.abs(moved.z() - z) < 0.01;
    }

    private void suggestions() throws Exception {
        bot.drain();
        int id = bot.suggest("/home ");
        Bot.Suggestions reply = bot.await(Bot.Suggestions.class, s -> s.id() == id, WAIT, "suggestions for /home");
        if (!reply.texts().contains("base")) {
            throw new CheckFailed("suggestions were " + reply.texts());
        }
    }

    private void refusedWithoutPermission() throws Exception {
        bot.drain();
        bot.command("pangea plugins");
        // The command is hidden from the player's tree, so vanilla answers as for an unknown command.
        String reply = bot.awaitChat(text -> true, WAIT, "any reply to /pangea plugins").text();
        if (!reply.contains("command.unknown")) {
            throw new CheckFailed("expected the unknown-command error, got: " + reply);
        }
    }

    private void allowedAsOperator() throws Exception {
        ServerProcess server = harness.server();
        int mark = server.mark();
        server.console("op " + name);
        server.awaitLine(mark, line -> line.contains(name) && line.contains("operator"), WAIT, "op confirmation");
        try {
            commandExpect("pangea plugins", "Pangea plugins (1)");
        } finally {
            mark = server.mark();
            server.console("deop " + name);
            server.awaitLine(mark, line -> line.contains(name) && line.contains("operator"), WAIT, "deop confirmation");
        }
    }

    private void rejoin() throws Exception {
        reconnect();
        bot.awaitChat(text -> text.contains("You have 1 home(s)"), WAIT, "join message counting 1 home");
    }

    private void restart() throws Exception {
        // Log out away from home, so that /home after the restart has to move the player.
        place(OVERWORLD, homeX, homeY + 8, homeZ, false);
        disconnect();
        harness.stopServer();
        harness.startServer();
        bot = harness.join(name);
        bot.awaitChat(text -> text.contains("You have 1 home(s)"), WAIT, "join message counting 1 home");
        expectHomeTeleport("home base", OVERWORLD, homeX, homeY, homeZ, false);
    }

    private void crossDimension() throws Exception {
        place(NETHER, 0.5, 100, 0.5, true);
        commandExpect("sethome nether", "Home 'nether' set.");
        place(OVERWORLD, homeX, homeY + 8, homeZ, true);

        expectHomeTeleport("home nether", NETHER, 0.5, 100, 0.5, true);
        expectHomeTeleport("home base", OVERWORLD, homeX, homeY, homeZ, true);
    }

    private void deleteHome() throws Exception {
        commandExpect("delhome nether", "Home 'nether' deleted.");
        commandExpect("homes", "Homes: base");
    }

    private void noExceptions() throws CheckFailed {
        List<String> bad = pangeaExceptions(harness.allServerLines());
        if (!bad.isEmpty()) {
            throw new CheckFailed(String.join(" | ", bad));
        }
    }

    /**
     * Exceptions that Pangea or a Pangea plugin logged, or that went through Pangea code; at most five.
     * Unrelated platform noise (a version check timing out, for instance) is not our concern.
     */
    static List<String> pangeaExceptions(List<String> lines) {
        List<String> bad = new ArrayList<>();
        for (int i = 0; i < lines.size() && bad.size() < 5; i++) {
            if (!lines.get(i).contains("Exception")) {
                continue;
            }
            boolean ours = isPangeaLogLine(lines.get(i)) || i > 0 && isPangeaLogLine(lines.get(i - 1));
            for (int j = i + 1; j < lines.size() && isStackLine(lines.get(j)) && !ours; j++) {
                ours = lines.get(j).contains("io.github.denfry.pangea");
            }
            if (ours) {
                bad.add(lines.get(i));
            }
        }
        return bad;
    }

    /** Pangea's loggers: "[Pangea]" on Paper and Fabric, "Pangea/" on NeoForge, "[pangea" on Velocity. */
    private static boolean isPangeaLogLine(String line) {
        return line.contains("Pangea") || line.contains("[pangea");
    }

    private static boolean isStackLine(String line) {
        String trimmed = line.strip();
        return trimmed.startsWith("at ") || trimmed.startsWith("Caused by") || trimmed.startsWith("...")
                || trimmed.startsWith("Suppressed");
    }

    private void reconnect() throws Exception {
        disconnect();
        bot = harness.join(name);
    }

    private void disconnect() throws Exception {
        ServerProcess server = harness.server();
        int mark = server.mark();
        bot.close();
        server.awaitLine(mark, line -> line.contains(name) && line.contains("left the game"), WAIT, "quit line");
    }
}
