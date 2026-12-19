#!/usr/bin/env bash
# Demarre l'interface Desktop Swing (RMI). Usage: start-client.sh [hote] [port-rmi]
set -euo pipefail
cd "$(dirname "$0")/.."
HOST="${1:-localhost}"
PORT="${2:-1099}"

# WSL/WSLg: forcer XWayland (evite le rendu blanc de Swing sous Wayland natif)
export DISPLAY="${DISPLAY:-:0}"
unset WAYLAND_DISPLAY
export LIBGL_ALWAYS_SOFTWARE=1
export _JAVA_AWT_WM_NONREPARENTING=1

exec java \
  -Dsun.java2d.opengl=false \
  -Dsun.java2d.xrender=false \
  -Dawt.useSystemAAFontSettings=on \
  -Dswing.aatext=true \
  -cp build/classes/common:build/classes/client \
  com.parking.client.ClientMain "$HOST" "$PORT"
