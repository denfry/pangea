#!/usr/bin/env bash
# Boots a real NeoForge server with the Pangea runtime and the homes example, runs a few console
# commands, stops it, and prints the Pangea lines of the log. Exit code 0 only if Pangea enabled
# the homes plugin and answered /pangea plugins. With CONFORMANCE=1 the conformance harness drives
# the server instead (see scripts/conformance.sh).
#
# Usage: scripts/smoke-neoforge.sh   (needs JAVA_HOME pointing at JDK 25; build first with
# ./gradlew :pangea-platform-neoforge:build :example-homes:build)
# Running it accepts the Minecraft EULA (https://aka.ms/MinecraftEULA) for run/neoforge-server.
set -euo pipefail

NEOFORGE=26.3.0.118
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
RUN="$ROOT/run/neoforge-server"
JAVA="${JAVA_HOME:?set JAVA_HOME to a JDK 25}/bin/java"
source "$ROOT/scripts/lib-smoke.sh"

mkdir -p "$RUN/mods" "$RUN/pangea/plugins"
ARGS_DIR="libraries/net/neoforged/neoforge/$NEOFORGE"
if [[ ! -d "$RUN/$ARGS_DIR" ]]; then
    INSTALLER="$RUN/neoforge-$NEOFORGE-installer.jar"
    curl -fsSL -o "$INSTALLER" \
        "https://maven.neoforged.net/releases/net/neoforged/neoforge/$NEOFORGE/neoforge-$NEOFORGE-installer.jar"
    (cd "$RUN" && "$JAVA" -jar "$INSTALLER" --installServer . > installer.log 2>&1)
fi
case "$(uname -s)" in
    MINGW*|MSYS*|CYGWIN*) ARGS_FILE="$ARGS_DIR/win_args.txt" ;;
    *) ARGS_FILE="$ARGS_DIR/unix_args.txt" ;;
esac

cp "$ROOT"/platform/neoforge/build/libs/pangea-neoforge-*.jar "$RUN/mods/pangea-neoforge.jar"
cp "$ROOT"/examples/homes/build/libs/example-homes-*.jar "$RUN/pangea/plugins/homes.jar"
echo "eula=true" > "$RUN/eula.txt"
printf 'server-port=25597\nonline-mode=false\nspawn-protection=0\nallow-flight=true\nwhite-list=false\n' > "$RUN/server.properties"

if [[ "${CONFORMANCE:-0}" == 1 ]]; then
    conformance_run "$RUN" 25597 neoforge "$JAVA" -Xmx2G "@$ARGS_FILE" nogui
    exit
fi

SMOKE_COMMANDS=$'pangea plugins\npangea commands\nhomes'
smoke_run "$RUN" 420 "$JAVA" -Xmx2G "@$ARGS_FILE" nogui

LOG="$RUN/console.plain.log"
sed 's/\x1b\[[0-9;]*m//g' "$RUN/console.log" > "$LOG"
grep -E 'Pangea|/(pangea|sethome|home|delhome|homes) |Only players|Exception' "$LOG" || true
# NeoForge logs a harmless netty native-transport error on Windows; only exceptions through Pangea count.
grep -q 'homes .* - enabled' "$LOG" && grep -q 'Pangea plugins (1)' "$LOG" && ! grep -q 'io.github.denfry.pangea' "$LOG"
