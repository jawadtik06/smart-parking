#!/usr/bin/env bash
# Demarre le serveur central (UDP + TCP + RMI).
# Usage: scripts/start-server.sh [fichier-configuration]
set -euo pipefail
cd "$(dirname "$0")/.."
CONFIG="${1:-config/server.properties}"
mkdir -p logs

# Classpath: jar autonome produit par Maven (mvn clean package) si present,
# sinon sortie du build javac (scripts/build.sh).
APP_JAR="app/target/parking-app.jar"
if [ -f "$APP_JAR" ]; then
  CP="$APP_JAR"
else
  CP="build/classes/common:build/classes/server"
fi

# -Djava.net.preferIPv4Stack=true : force RMI a ecouter sur 0.0.0.0 (IPv4)
# indispensable sous WSL2 pour que le client Windows puisse se connecter
exec java \
  -Djava.net.preferIPv4Stack=true \
  -Djava.rmi.server.hostname=127.0.0.1 \
  -cp "$CP" \
  com.parking.server.ServerMain "$CONFIG"
