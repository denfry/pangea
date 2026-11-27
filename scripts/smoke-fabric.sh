#!/usr/bin/env bash
# Boots a real Fabric server with Fabric API, the Pangea runtime and the homes example, runs a few
# console commands, stops it, and prints the Pangea lines of the log. Exit code 0 only if Pangea
# enabled the homes plugin and answered /pangea plugins.
#
# Usage: scripts/smoke-fabric.sh   (needs JAVA_HOME pointing at JDK 25; build first with
# ./gradlew :pangea-platform-fabric:build :example-homes:build)
# Running it accepts the Minecraft EULA (https://aka.ms/MinecraftEULA) for run/fabric-server.
set -euo pipefail

MINECRAFT=26.3
LOADER=0.20.1
INSTALLER=1.1.2
FABRIC_API=0.166.2+26.3
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
RUN="$ROOT/run/fabric-server"
JAVA="${JAVA_HOME:?set JAVA_HOME to a JDK 25}/bin/java"
source "$ROOT/scripts/lib-smoke.sh"

mkdir -p "$RUN/mods" "$RUN/pangea/plugins"
LAUNCHER="$RUN/fabric-server-$MINECRAFT-$LOADER.jar"
if [[ ! -f "$LAUNCHER" ]]; then
    curl -fsSL -o "$LAUNCHER" "https://meta.fabricmc.net/v2/versions/loader/$MINECRAFT/$LOADER/$INSTALLER/server/jar"
fi
API_JAR="$RUN/mods/fabric-api-$FABRIC_API.jar"
if [[ ! -f "$API_JAR" ]]; then
    curl -fsSL -o "$API_JAR" \
        "https://maven.fabricmc.net/net/fabricmc/fabric-api/fabric-api/$FABRIC_API/fabric-api-$FABRIC_API.jar"
fi

cp "$ROOT"/platform/fabric/build/libs/pangea-fabric-*.jar "$RUN/mods/pangea-fabric.jar"
cp "$ROOT"/examples/homes/build/libs/example-homes-*.jar "$RUN/pangea/plugins/homes.jar"
echo "eula=true" > "$RUN/eula.txt"
printf 'server-port=25598\nonline-mode=false\nspawn-protection=0\nallow-flight=true
white-list=false\n' > "$RUN/server.properties"

if [[ "${CONFORMANCE:-0}" == 1 ]]; then
    conformance_run "$RUN" 25598 fabric "$JAVA" -Xmx2G -jar "$LAUNCHER" nogui
    exit
fi

SMOKE_COMMANDS=$'pangea plugins\npangea commands\nhomes'
smoke_run "$RUN" 420 "$JAVA" -Xmx2G -jar "$LAUNCHER" nogui

LOG="$RUN/console.plain.log"
sed 's/\x1b\[[0-9;]*m//g' "$RUN/console.log" > "$LOG"
grep -E 'Pangea|/(pangea|sethome|home|delhome|homes) |Only players|Exception' "$LOG" || true
grep -q 'homes .* - enabled' "$LOG" && grep -q 'Pangea plugins (1)' "$LOG" && ! grep -q 'Exception' "$LOG"
