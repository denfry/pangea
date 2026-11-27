#!/usr/bin/env bash
# Boots a real Paper server with the Pangea runtime and the homes example, runs a few console
# commands, stops it, and prints the Pangea lines of the log. Exit code 0 only if Pangea enabled
# the homes plugin and answered /pangea plugins.
#
# Usage: scripts/smoke-paper.sh [build]            Paper (default build 263)
#        PROJECT=folia scripts/smoke-paper.sh 28   Folia, same Pangea jar
# Needs JAVA_HOME pointing at JDK 25; build first with
# ./gradlew :pangea-platform-paper:build :example-homes:build
# Running it accepts the Minecraft EULA (https://aka.ms/MinecraftEULA) for run/<project>.
set -euo pipefail

PROJECT="${PROJECT:-paper}"
BUILD="${1:-263}"
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
RUN="$ROOT/run/$PROJECT"
JAVA="${JAVA_HOME:?set JAVA_HOME to a JDK 25}/bin/java"
source "$ROOT/scripts/lib-smoke.sh"

mkdir -p "$RUN/plugins" "$RUN/pangea/plugins"
JAR="$RUN/$PROJECT-26.3-$BUILD.jar"
if [[ ! -f "$JAR" ]]; then
    URL=$(curl -fsS "https://fill.papermc.io/v3/projects/$PROJECT/versions/26.3/builds/$BUILD" \
        | python -c "import json,sys;print(json.load(sys.stdin)['downloads']['server:default']['url'])")
    curl -fsSL -o "$JAR" "$URL"
fi

cp "$ROOT"/platform/paper/build/libs/pangea-paper-*.jar "$RUN/plugins/pangea-paper.jar"
cp "$ROOT"/examples/homes/build/libs/example-homes-*.jar "$RUN/pangea/plugins/homes.jar"
echo "eula=true" > "$RUN/eula.txt"
printf 'server-port=25596\nonline-mode=false\nspawn-protection=0\nallow-flight=true
white-list=false\n' > "$RUN/server.properties"

if [[ "${CONFORMANCE:-0}" == 1 ]]; then
    conformance_run "$RUN" 25596 "$PROJECT" "$JAVA" -Xmx2G -jar "$JAR" --nogui
    exit
fi

SMOKE_COMMANDS=$'pangea plugins\npangea commands\nhomes'
smoke_run "$RUN" 300 "$JAVA" -Xmx2G -jar "$JAR" --nogui

LOG="$RUN/console.plain.log"
sed 's/\x1b\[[0-9;]*m//g' "$RUN/console.log" > "$LOG"
grep -E '\[Pangea\]|Pangea plugins|/(pangea|sethome|home|delhome|homes) |Only players|Exception' "$LOG" || true
grep -q 'homes .* - enabled' "$LOG" && grep -q 'Pangea plugins (1)' "$LOG" && ! grep -q 'Exception' "$LOG"
