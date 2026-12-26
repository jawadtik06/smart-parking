#!/usr/bin/env bash
# Campagne de tests automatisee: demarre un serveur dedie (timeout d'inactivite court)
# et trois agents (dont un avec coupures simulees), execute le client de test RMI
# puis arrete proprement les processus.
set -euo pipefail
cd "$(dirname "$0")/.."

PIDS=()
mkdir -p logs
cleanup() {
  for pid in "${PIDS[@]:-}"; do
    kill "$pid" 2>/dev/null || true
  done
}
trap cleanup EXIT

# Classpath: jar autonome Maven (mvn clean package) ou build javac (build.sh).
APP_JAR="app/target/parking-app.jar"
if [ -f "$APP_JAR" ]; then
  CP="$APP_JAR"
else
  CP="build/classes/common:build/classes/server:build/classes/agent:build/classes/scenario"
fi

echo "=== Demarrage du serveur de test (UDP 6100 / TCP 6101 / RMI 1109)"
java -cp "$CP" com.parking.server.ServerMain config/server-scenario.properties \
  > logs/server-scenario.out 2>&1 &
PIDS+=($!)

sleep 2

for cfg in config/agent-scenario-01.properties config/agent-scenario-02.properties config/agent-scenario-03.properties; do
  echo "=== Demarrage de l'agent $cfg"
  java -cp "$CP" com.parking.agent.ParkingAgent "$cfg" \
    > "logs/agent-$(basename "$cfg" .properties).out" 2>&1 &
  PIDS+=($!)
done

sleep 8

echo "=== Execution du client de scenarios RMI"
java -cp "$CP" com.parking.scenario.ScenarioTest localhost 1109
STATUS=$?

echo "=== Journaux: logs/server-scenario.out, logs/agent-agent-scenario-0*.out, logs/history-scenario.log"
exit $STATUS
