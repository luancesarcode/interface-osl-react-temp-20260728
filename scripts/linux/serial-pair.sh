#!/usr/bin/env bash
# Cria um par serial virtual (equivalente ao COM6 <-> COM7 do Windows).
#   /tmp/ttyOSL6 -> simulador     /tmp/ttyOSL7 -> backend do aplicativo
set -euo pipefail
A="${OSL_SIM_PORT:-/tmp/ttyOSL6}"
B="${OSL_SERIAL_PORT:-/tmp/ttyOSL7}"
command -v socat >/dev/null || { echo "socat não instalado (sudo pacman -S socat)"; exit 1; }
echo "Par serial virtual: $A <-> $B (Ctrl+C para encerrar)"
exec socat -d -d "pty,raw,echo=0,link=$A" "pty,raw,echo=0,link=$B"
