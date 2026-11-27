package io.github.denfry.pangea.conformance;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Plays the homes plugin on a network: Velocity in front of two Paper backends, lobby and survival,
 * prepared by {@code scripts/smoke-velocity.sh}. The same homes jar runs everywhere; Velocity loads
 * its proxy entrypoint ({@code /network-homes}), the backends its server entrypoint. The bot is a
 * vanilla client connected to the proxy.
 */
final class NetworkScenario {

    private static final Duration WAIT = Duration.ofSeconds(15);
    private static final String PROXY = "velocity";
    private static final List<String> BACKENDS = List.of("lobby", "survival");

    private final Conformance harness;
    private final Path network;
    private final String java;
    private final String name = "pg" + ThreadLocalRandom.current().nextInt(100_000, 1_000_000);
    private final Map<String, ServerProcess> running = new LinkedHashMap<>();
    /** Output of members that were stopped, kept for the final exception check. */
    private final List<String> stoppedOutput = new ArrayList<>();
    private Bot bot;

    NetworkScenario(Conformance harness, Path network, String java) {
        this.harness = harness;
        this.network = network;
        this.java = java;
    }

    void run() throws Exception {
        if (!harness.check("the backends and Velocity start, each with Pangea and the homes plugin", this::start)) {
            return;
        }
        if (!harness.check("a vanilla client joins through Velocity and reaches the lobby", this::join)) {
            return;
        }
        harness.check("the proxy join event greets the player from the proxy part", () ->
                bot.awaitChat(text -> text.contains("No network home yet"), WAIT, "proxy greeting"));
        harness.check("server commands reach the backend's Pangea through the proxy", () ->
                commandExpect("homes", "No homes yet"));
        harness.check("/network-homes without a home is refused with a message from the proxy", () ->
                commandExpect("network-homes", "No network home yet. /network-homes set"));
        harness.check("/network-homes set saves the server the player is on", this::setNetworkHome);
        harness.check("/network-homes sends the player to the saved server", this::goNetworkHome);
        harness.check("/network-homes on the saved server says so instead of reconnecting", () ->
                commandExpect("network-homes", "You are already on your network home survival."));
        harness.check("the proxy part's data survives a proxy restart", this::restartProxy);
        harness.check("the proxy console runs Pangea's own command", this::proxyConsole);
        harness.check("no exception in any log comes from Pangea", this::noExceptions);
        if (bot != null) {
            bot.close();
        }
    }

    private void start() throws Exception {
        for (String backend : BACKENDS) {
            launch(backend, List.of(java, "-Xmx2G", "-jar", "server.jar", "--nogui"));
        }
        launch(PROXY, List.of(java, "-Xmx512M", "-jar", "server.jar"));
        for (ServerProcess process : running.values()) {
            Conformance.awaitReady(process);
        }
        ServerProcess proxy = running.get(PROXY);
        proxy.awaitLine(0, line -> line.contains("Pangea API") && line.contains("on velocity"), WAIT,
                "Pangea's summary for velocity");
    }

    private void launch(String member, List<String> command) throws IOException {
        Path dir = network.resolve(member);
        Path log = dir.resolve("conformance.log");
        Files.deleteIfExists(log);
        running.put(member, ServerProcess.start(dir, command, log));
    }

    private void join() throws Exception {
        ServerProcess lobby = running.get("lobby");
        int mark = lobby.mark();
        bot = harness.join(name);
        lobby.awaitLine(mark, line -> line.contains(name) && line.contains("joined the game"), WAIT,
                "the lobby's join line");
    }

    private void commandExpect(String command, String expected) throws Exception {
        bot.drain();
        bot.command(command);
        bot.awaitChat(text -> text.contains(expected), WAIT, "reply containing \"" + expected + "\" to /" + command);
    }

    /** Uses Velocity's own {@code /server} to move between backends, then waits for the new login. */
    private void switchTo(String backend) throws Exception {
        ServerProcess target = running.get(backend);
        int mark = target.mark();
        bot.drain();
        bot.command("server " + backend);
        bot.await(Bot.Joined.class, joined -> true, WAIT, "login on " + backend + " (setup)");
        target.awaitLine(mark, line -> line.contains(name) && line.contains("joined the game"), WAIT,
                backend + "'s join line (setup)");
    }

    private void setNetworkHome() throws Exception {
        switchTo("survival");
        commandExpect("network-homes set", "Network home set to survival.");
    }

    private void goNetworkHome() throws Exception {
        switchTo("lobby");
        ServerProcess survival = running.get("survival");
        int mark = survival.mark();
        bot.drain();
        bot.command("network-homes");
        bot.await(Bot.Joined.class, joined -> true, WAIT, "login on survival");
        bot.awaitChat(text -> text.contains("Welcome to your network home survival."), WAIT, "arrival message");
        survival.awaitLine(mark, line -> line.contains(name) && line.contains("joined the game"), WAIT,
                "survival's join line");
    }

    private void restartProxy() throws Exception {
        bot.close();
        stop(PROXY);
        launch(PROXY, List.of(java, "-Xmx512M", "-jar", "server.jar"));
        Conformance.awaitReady(running.get(PROXY));
        bot = harness.join(name);
        bot.awaitChat(text -> text.contains("Your network home is survival."), WAIT, "greeting naming survival");
    }

    private void proxyConsole() throws Exception {
        ServerProcess proxy = running.get(PROXY);
        int mark = proxy.mark();
        proxy.console("pangea commands");
        proxy.awaitLine(mark, line -> line.contains("/network-homes") && line.contains("homes.network"), WAIT,
                "/network-homes in the proxy's command list");
    }

    private void noExceptions() throws CheckFailed {
        List<String> lines = new ArrayList<>(stoppedOutput);
        running.values().forEach(process -> lines.addAll(process.linesSince(0)));
        List<String> bad = HomesScenario.pangeaExceptions(lines);
        if (!bad.isEmpty()) {
            throw new CheckFailed(String.join(" | ", bad));
        }
    }

    private void stop(String member) throws InterruptedException {
        ServerProcess process = running.remove(member);
        if (process != null) {
            // Velocity's stop command is "end"; servers use "stop".
            if (member.equals(PROXY)) {
                process.console("end");
            }
            process.stop(Duration.ofMinutes(2));
            stoppedOutput.addAll(process.linesSince(0));
        }
    }

    /** Stops the proxy first, so backends see players leave the normal way. */
    void stopAll() throws InterruptedException {
        stop(PROXY);
        for (String backend : BACKENDS) {
            stop(backend);
        }
    }
}
