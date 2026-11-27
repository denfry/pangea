#!/usr/bin/env bash
# Shared by the smoke scripts: starts a server as a coprocess, waits for it, feeds console commands,
# stops it and checks the log. With CONFORMANCE=1 the scripts hand the prepared server to the
# conformance harness instead (conformance_run).
#
# smoke_run <run-dir> <timeout-seconds> <server command...>
#   Commands to send are read from SMOKE_COMMANDS (newline-separated); the log ends up in
#   <run-dir>/console.log.

smoke_run() {
    local run="$1" timeout="$2"
    shift 2
    local log="$run/console.log"
    : > "$log"

    coproc SERVER { cd "$run" && exec "$@" > "$log" 2>&1; }
    local pid=$SERVER_PID
    local input="${SERVER[1]}"

    local deadline=$((SECONDS + timeout))
    until grep -q 'Done (' "$log"; do
        if (( SECONDS > deadline )) || ! kill -0 "$pid" 2>/dev/null; then
            echo "Server did not start within ${timeout}s"; tail -40 "$log"
            kill "$pid" 2>/dev/null || true
            return 1
        fi
        sleep 2
    done

    printf '%s\n' "$SMOKE_COMMANDS" >&"$input"
    sleep 3
    echo stop >&"$input"
    deadline=$((SECONDS + 120))
    while kill -0 "$pid" 2>/dev/null; do
        if (( SECONDS > deadline )); then
            echo "Server did not stop within 120s; killing it"; kill "$pid" 2>/dev/null || true
            return 1
        fi
        sleep 1
    done
}

# conformance_run <run-dir> <port> <platform> <java> <server command...>
#   Runs the conformance harness (conformance/build/libs/pangea-conformance.jar). It starts,
#   restarts and stops the server itself and drives it with a vanilla-protocol bot.
conformance_run() {
    local run="$1" port="$2" platform="$3" java="$4"
    shift 3
    local harness
    harness="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)/conformance/build/libs/pangea-conformance.jar"
    "$java" -jar "$harness" --dir "$run" --port "$port" --platform "$platform" -- "$@"
}
