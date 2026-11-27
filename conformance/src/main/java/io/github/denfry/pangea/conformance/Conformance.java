package io.github.denfry.pangea.conformance;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Runs the conformance scenarios against one server.
 *
 * <pre>
 * java -jar pangea-conformance.jar --dir run/paper --port 25599 --platform paper -- java -jar paper.jar --nogui
 * </pre>
 *
 * The harness owns the server process: it starts it, restarts it to check persistence and stops it.
 * Exit code 0 only if every check passed.
 */
public final class Conformance {

    private final Path directory;
    private final List<String> command;
    private final int port;
    private final Path log;
    private final List<Result> results = new ArrayList<>();
    private ServerProcess server;
    private int serverStartMark;
    private final List<String> serverLines = new ArrayList<>();

    record Result(String name, boolean passed, String detail, Duration took) {
    }

    @FunctionalInterface
    interface Check {
        void run() throws Exception;
    }

    private Conformance(Path directory, List<String> command, int port) {
        this.directory = directory;
        this.command = command;
        this.port = port;
        this.log = directory.resolve("conformance.log");
    }

    public static void main(String[] args) throws Exception {
        Path dir = null;
        Path network = null;
        int port = 25565;
        String platform = "unknown";
        int split = Arrays.asList(args).indexOf("--");
        if (split < 0 || split == args.length - 1) {
            usage();
        }
        for (int i = 0; i < split; i += 2) {
            if (i + 1 >= split) {
                usage();
            }
            switch (args[i]) {
                case "--dir" -> dir = Path.of(args[i + 1]).toAbsolutePath();
                case "--network" -> network = Path.of(args[i + 1]).toAbsolutePath();
                case "--port" -> port = Integer.parseInt(args[i + 1]);
                case "--platform" -> platform = args[i + 1];
                default -> usage();
            }
        }
        if ((dir == null) == (network == null)) {
            usage();
        }
        List<String> command = List.of(args).subList(split + 1, args.length);
        boolean passed;
        if (network != null) {
            Conformance harness = new Conformance(network, command, port);
            NetworkScenario scenario = new NetworkScenario(harness, network, command.getFirst());
            try {
                scenario.run();
            } finally {
                scenario.stopAll();
                passed = harness.report(platform);
            }
        } else {
            Conformance harness = new Conformance(dir, command, port);
            Files.deleteIfExists(harness.log);
            try {
                new HomesScenario(harness).run();
            } finally {
                harness.stopServer();
                passed = harness.report(platform);
            }
        }
        System.exit(passed ? 0 : 1);
    }

    private static void usage() {
        System.err.println("usage: --dir <server dir> [--port <port>] [--platform <name>] -- <server command...>");
        System.err.println("   or: --network <network dir> [--port <proxy port>] [--platform <name>] -- <java>");
        System.exit(2);
    }

    /** Runs one named check; a failure is recorded and the scenario continues. */
    boolean check(String name, Check check) {
        long start = System.nanoTime();
        String detail = "";
        boolean passed;
        try {
            check.run();
            passed = true;
        } catch (CheckFailed e) {
            passed = false;
            detail = e.getMessage();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            passed = false;
            detail = "interrupted";
        } catch (Exception e) {
            passed = false;
            detail = e.toString();
        }
        Duration took = Duration.ofNanos(System.nanoTime() - start);
        results.add(new Result(name, passed, detail, took));
        System.out.printf("%s  %s%s%n", passed ? "PASS" : "FAIL", name, passed ? "" : ": " + detail);
        return passed;
    }

    void startServer() throws IOException, InterruptedException, CheckFailed {
        server = ServerProcess.start(directory, command, log);
        serverStartMark = 0;
        awaitReady(server);
    }

    /** Waits until a freshly started server or proxy is done starting and Pangea has enabled its plugins. */
    static void awaitReady(ServerProcess process) throws InterruptedException, CheckFailed {
        process.awaitLine(0, line -> line.contains("Done ("), Duration.ofMinutes(5), "\"Done (\" startup line");
        // Some platforms (Fabric) enable Pangea plugins after printing "Done".
        process.awaitLine(0, line -> line.contains("Pangea API") && line.contains("plugin(s)"), Duration.ofMinutes(1),
                "Pangea's plugin summary");
    }

    void stopServer() throws InterruptedException {
        if (server != null) {
            server.stop(Duration.ofMinutes(2));
            serverLines.addAll(server.linesSince(serverStartMark));
            server = null;
        }
    }

    ServerProcess server() throws CheckFailed {
        if (server == null) {
            throw new CheckFailed("server is not running");
        }
        return server;
    }

    Bot join(String name) throws IOException, InterruptedException {
        return Bot.join("127.0.0.1", port, name, Duration.ofSeconds(60));
    }

    /** Every server output line from all runs so far, including the current one. */
    List<String> allServerLines() {
        List<String> all = new ArrayList<>(serverLines);
        if (server != null) {
            all.addAll(server.linesSince(serverStartMark));
        }
        return all;
    }

    private boolean report(String platform) {
        long passed = results.stream().filter(Result::passed).count();
        // In network mode every member keeps its own log in its directory.
        String logs = Files.exists(log) ? log.toString()
                : directory + java.io.File.separator + "<member>" + java.io.File.separator + log.getFileName();
        System.out.printf("%nConformance on %s: %d/%d checks passed (server log: %s)%n",
                platform, passed, results.size(), logs);
        return !results.isEmpty() && passed == results.size();
    }
}
