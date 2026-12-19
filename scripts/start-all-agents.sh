#!/usr/bin/env bash
# Demarre les trois agents de demonstration, chacun dans son propre terminal.
set -euo pipefail
cd "$(dirname "$0")/.."
for cfg in config/agent-01.properties config/agent-02.properties config/agent-03.properties; do
  if command -v gnome-terminal >/dev/null 2>&1; then
    gnome-terminal -- bash "$PWD/scripts/start-agent.sh" "$cfg"
  elif command -v xterm >/dev/null 2>&1; then
    xterm -title "$(basename "$cfg")" -e bash "$PWD/scripts/start-agent.sh" "$cfg" &
  else
    echo "Aucun terminal graphique detecte: lancez '$0' config/agent-XX.properties manuellement"
    exit 1
  fi
done
echo "Trois agents demarres."
