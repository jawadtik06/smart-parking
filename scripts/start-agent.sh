#!/usr/bin/env bash
# Demarre un agent de parking dans un terminal separe.
# Usage: scripts/start-agent.sh config/agent-01.properties
set -euo pipefail
cd "$(dirname "$0")/.."
CONFIG="${1:?Usage: start-agent.sh <fichier-configuration.properties>}"
java -cp build/classes/common:build/classes/agent com.parking.agent.ParkingAgent "$CONFIG"
