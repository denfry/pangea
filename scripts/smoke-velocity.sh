#!/usr/bin/env bash
# Prepares a small network in run/network: Velocity on port 25600 in front of two Paper backends,
# lobby (25601) and survival (25602), with modern forwarding. Every member runs the Pangea runtime
# and the same homes jar: the backends load its server entrypoint, Velocity its proxy entrypoint.
#
# Without CONFORMANCE=1 it boots Velocity alone, asks it for /pangea plugins and stops it. With
# CONFORMANCE=1 (see scripts/conformance.sh) the harness runs the whole network and plays it with a bot.
#
# Usage: scripts/smoke-velocity.sh   (needs JAVA_HOME pointing at JDK 25 and python; build first with
# ./gradlew build)
# Running it accepts the Minecraft EULA (https://aka.ms/MinecraftEULA) for the backends under run/network.
set -euo pipefail

VELOCITY_URL="https://fill-data.papermc.io/v1/objects/0844bcabdcdb4f5b875906fd4c3365bc1bb76918e42bc595ed88ad195258dd75/velocity-4.3.1-45.jar"
PAPER_BUILD=263
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
NET="$ROOT/run/network"
JAVA="${JAVA_HOME:?set JAVA_HOME to a JDK 25}/bin/java"
source "$ROOT/scripts/lib-smoke.sh"

mkdir -p "$NET/velocity/plugins" "$NET/velocity/pangea/plugins"
[[ -f "$NET/velocity/server.jar" ]] || curl -fsSL -o "$NET/velocity/server.jar" "$VELOCITY_URL"
PAPER_JAR="$ROOT/run/paper/paper-26.3-$PAPER_BUILD.jar"
if [[ ! -f "$PAPER_JAR" ]]; then
    mkdir -p "$ROOT/run/paper"
    URL=$(curl -fsS "https://fill.papermc.io/v3/projects/paper/versions/26.3/builds/$PAPER_BUILD" \
        | python -c "import json,sys;print(json.load(sys.stdin)['downloads']['server:default']['url'])")
    curl -fsSL -o "$PAPER_JAR" "$URL"
fi

# One secret per network, shared by Velocity and both backends.
SECRET_FILE="$NET/velocity/forwarding.secret"
[[ -s "$SECRET_FILE" ]] || python -c "import secrets;print(secrets.token_hex(24),end='')" > "$SECRET_FILE"
SECRET="$(cat "$SECRET_FILE")"

# Velocity's own default config, with the test network's settings.
unzip -p "$NET/velocity/server.jar" default-velocity.toml | python -c '
import re, sys
text = sys.stdin.read()
def setting(key, value):
    global text
    text, count = re.subn(r"(?m)^" + re.escape(key) + r" = .*$", key + " = " + value, text, count=1)
    assert count == 1, key
setting("bind", "\"0.0.0.0:25600\"")
setting("online-mode", "false")
setting("force-key-authentication", "false")
setting("player-info-forwarding-mode", "\"modern\"")
setting("login-ratelimit", "0")
servers = "[servers]\nlobby = \"127.0.0.1:25601\"\nsurvival = \"127.0.0.1:25602\"\ntry = [\n    \"lobby\"\n]\n"
text = re.sub(r"(?ms)^\[servers\].*?(?=^\[forced-hosts\])", lambda m: servers + "\n", text)
text = re.sub(r"(?ms)^\[forced-hosts\].*?(?=^\[advanced\])", "[forced-hosts]\n\n", text)
sys.stdout.write(text)
' > "$NET/velocity/velocity.toml"
cp "$ROOT"/platform/velocity/build/libs/pangea-velocity-*.jar "$NET/velocity/plugins/pangea-velocity.jar"
cp "$ROOT"/examples/homes/build/libs/example-homes-*.jar "$NET/velocity/pangea/plugins/homes.jar"

port=25601
for backend in lobby survival; do
    dir="$NET/$backend"
    mkdir -p "$dir/plugins" "$dir/pangea/plugins" "$dir/config"
    cp "$PAPER_JAR" "$dir/server.jar"
    cp "$ROOT"/platform/paper/build/libs/pangea-paper-*.jar "$dir/plugins/pangea-paper.jar"
    cp "$ROOT"/examples/homes/build/libs/example-homes-*.jar "$dir/pangea/plugins/homes.jar"
    echo "eula=true" > "$dir/eula.txt"
    printf 'server-port=%s\nonline-mode=false\nspawn-protection=0\nallow-flight=true\nwhite-list=false\n' \
        "$port" > "$dir/server.properties"
    printf 'proxies:\n  velocity:\n    enabled: true\n    online-mode: false\n    secret: %s\n' \
        "$SECRET" > "$dir/config/paper-global.yml"
    port=$((port + 1))
done

if [[ "${CONFORMANCE:-0}" == 1 ]]; then
    "$JAVA" -jar "$ROOT/conformance/build/libs/pangea-conformance.jar" \
        --network "$NET" --port 25600 --platform velocity -- "$JAVA"
    exit
fi

SMOKE_COMMANDS='pangea plugins'
smoke_run "$NET/velocity" 180 "$JAVA" -Xmx512M -jar server.jar

LOG="$NET/velocity/console.plain.log"
sed 's/\x1b\[[0-9;]*m//g' "$NET/velocity/console.log" > "$LOG"
grep -E 'pangea|Pangea|Exception' "$LOG" || true
grep -q 'homes .* - enabled' "$LOG" && grep -q 'Pangea plugins (1)' "$LOG" && ! grep -q 'io.github.denfry.pangea' "$LOG"
