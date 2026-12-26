#!/usr/bin/env bash
# Demarre un agent de parking dans un terminal separe.
# Usage: scripts/start-agent.sh config/agent-01.properties
set -euo pipefail
cd "$(dirname "$0")/.."
CONFIG="${1:?Usage: start-agent.sh <fichier-configuration.properties>}"

APP_JAR="app/target/parking-app.jar"
if [ -f "$APP_JAR" ]; then
  CP="$APP_JAR"
else
  CP="build/classes/common:build/classes/agent"
fi

exec java -cp "$CP" com.parking.agent.ParkingAgent "$CONFIG"
