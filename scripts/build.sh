#!/usr/bin/env bash
# Compilation complete du projet (modules common, server, agent, client, scenario).
set -euo pipefail
cd "$(dirname "$0")/.."

ROOT="$(pwd)"
BUILD="$ROOT/build"

rm -rf "$BUILD"
mkdir -p "$BUILD/classes/common" "$BUILD/classes/server" "$BUILD/classes/agent" \
         "$BUILD/classes/client" "$BUILD/classes/scenario" "$BUILD/jar"

CP_COMMON="$BUILD/classes/common"
CP_SERVER="$CP_COMMON:$BUILD/classes/server"
CP_AGENT="$CP_COMMON:$BUILD/classes/agent"
CP_CLIENT="$CP_COMMON:$BUILD/classes/client"
CP_SCENARIO="$CP_COMMON:$BUILD/classes/scenario"

compile() {
  local module="$1" cp="$2"
  echo "--- Compilation du module $module"
  find "$ROOT/$module/src/main/java" -name '*.java' > "$BUILD/$module.sources"
  javac -encoding UTF-8 -d "$BUILD/classes/$module" -cp "$cp" @"$BUILD/$module.sources"
}

compile common "$CP_COMMON"
compile server "$CP_SERVER"
compile agent "$CP_AGENT"
compile client "$CP_CLIENT"
compile scenario "$CP_SCENARIO"

for m in common server agent client scenario; do
  jar --create --file "$BUILD/jar/parking-$m.jar" -C "$BUILD/classes/$m" .
done

# Jar autonome ("fat jar") de l'application: fusion des classes de tous les
# modules dans une archive unique. Le Main-Class ouvre l'interface Desktop;
# les autres points d'entree restent lancables via -cp (serveur, agent, scenarios).
FAT_CLASSES="$BUILD/classes/app"
FAT_STAGE="$BUILD/fat-stage"
rm -rf "$FAT_CLASSES" "$FAT_STAGE"
mkdir -p "$FAT_CLASSES" "$FAT_STAGE"
for m in common server agent client scenario; do
  cp -r "$BUILD/classes/$m"/. "$FAT_CLASSES"/
done
printf 'Main-Class: com.parking.client.ClientMain\n' > "$FAT_STAGE/MANIFEST.MF"
jar --create --file "$BUILD/jar/parking-app.jar" \
    --manifest "$FAT_STAGE/MANIFEST.MF" -C "$FAT_CLASSES" .
rm -rf "$FAT_STAGE"

cp -r "$ROOT/config" "$BUILD/config"
mkdir -p "$ROOT/logs" "$BUILD/logs"

echo "--- Compilation terminee: jars dans $BUILD/jar"
echo "    Jar executable autonome: $BUILD/jar/parking-app.jar"
