#!/usr/bin/env bash
# Runs the conformance scenarios with a vanilla-protocol bot against a real server.
#
# Usage: scripts/conformance.sh paper|folia|fabric|neoforge|velocity
# Needs JAVA_HOME pointing at JDK 25; build first with ./gradlew build.
# Running it accepts the Minecraft EULA (https://aka.ms/MinecraftEULA) for the server under run/.
set -euo pipefail
SCRIPTS="$(cd "$(dirname "$0")" && pwd)"
export CONFORMANCE=1
case "${1:-}" in
    paper) exec "$SCRIPTS/smoke-paper.sh" ;;
    folia) PROJECT=folia exec "$SCRIPTS/smoke-paper.sh" 28 ;;
    fabric) exec "$SCRIPTS/smoke-fabric.sh" ;;
    neoforge) exec "$SCRIPTS/smoke-neoforge.sh" ;;
    velocity) exec "$SCRIPTS/smoke-velocity.sh" ;;
    *) echo "usage: $0 paper|folia|fabric|neoforge|velocity" >&2; exit 2 ;;
esac
