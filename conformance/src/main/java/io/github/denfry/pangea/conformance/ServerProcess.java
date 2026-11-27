package io.github.denfry.pangea.conformance;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;
import java.util.regex.Pattern;

/** A server process whose console the harness reads and writes. Output is also appended to a log file. */
final class ServerProcess {

    private static final Pattern ANSI = Pattern.compile("\u001B\\[[0-9;]*[A-Za-z]");

    private final Process process;
    private final PrintWriter console;
    private final List<String> lines = new ArrayList<>();
    private final Thread pump;

    private ServerProcess(Process process, Writer log) {
        this.process = process;
        this.console = new PrintWriter(new OutputStreamWriter(process.getOutputStream(), StandardCharsets.UTF_8), true);
        this.pump = Thread.ofPlatform().daemon().name("server-output").start(() -> pump(log));
    }

    static ServerProcess start(Path directory, List<String> command, Path log) throws IOException {
        Process process = new ProcessBuilder(command)
                .directory(directory.toFile())
                .redirectErrorStream(true)
                .start();
        Writer writer = Files.newBufferedWriter(log, StandardCharsets.UTF_8,
                StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        return new ServerProcess(process, writer);
    }

    private void pump(Writer log) {
        try (log; BufferedReader reader = new BufferedReader(
                new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
            for (String line = reader.readLine(); line != null; line = reader.readLine()) {
                String plain = ANSI.matcher(line).replaceAll("");
                log.write(plain);
                log.write(System.lineSeparator());
                log.flush();
                synchronized (lines) {
                    lines.add(plain);
                    lines.notifyAll();
                }
            }
        } catch (IOException e) {
            synchronized (lines) {
                lines.add("[harness] server output closed: " + e);
                lines.notifyAll();
            }
        }
    }

    /** The index of the next line; pass it to {@link #awaitLine} to only look at later output. */
    int mark() {
        synchronized (lines) {
            return lines.size();
        }
    }

    List<String> linesSince(int mark) {
        synchronized (lines) {
            return List.copyOf(lines.subList(mark, lines.size()));
        }
    }

    String awaitLine(int from, Predicate<String> wanted, Duration timeout, String what)
            throws InterruptedException, CheckFailed {
        long deadline = System.nanoTime() + timeout.toNanos();
        int next = from;
        synchronized (lines) {
            while (true) {
                for (; next < lines.size(); next++) {
                    if (wanted.test(lines.get(next))) {
                        return lines.get(next);
                    }
                }
                long left = deadline - System.nanoTime();
                if (left <= 0) {
                    throw new CheckFailed("no " + what + " in the server log within " + timeout.toSeconds() + "s");
                }
                if (!process.isAlive() && !pump.isAlive()) {
                    throw new CheckFailed("server exited (code " + process.exitValue() + ") before " + what);
                }
                lines.wait(Math.max(1, Math.min(TimeUnit.NANOSECONDS.toMillis(left), 500)));
            }
        }
    }

    void console(String command) {
        console.println(command);
    }

    /** Sends {@code stop} and waits; kills the process if it does not exit in time. */
    boolean stop(Duration timeout) throws InterruptedException {
        if (process.isAlive()) {
            console("stop");
        }
        boolean exited = process.waitFor(timeout.toMillis(), TimeUnit.MILLISECONDS);
        if (!exited) {
            process.descendants().forEach(ProcessHandle::destroyForcibly);
            process.destroyForcibly();
            process.waitFor(30, TimeUnit.SECONDS);
        }
        pump.join(5_000);
        return exited;
    }
}
