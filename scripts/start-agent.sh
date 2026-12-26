#!/usr/bin/env bash
# Demarre un agent de parking depuis les sorties Maven.
# Usage: scripts/start-agent.sh config/agent-01.properties
set -euo pipefail
cd "$(dirname "$0")/.."
CONFIG="${1:?Usage: start-agent.sh <fichier-configuration.properties>}"

CP="common/target/classes:agent/target/classes"

exec java -cp "$CP" com.parking.agent.ParkingAgent "$CONFIG"
