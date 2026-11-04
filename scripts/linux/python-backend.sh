#!/usr/bin/env bash
# Interpretador usado pelo Electron em desenvolvimento (OSL_PYTHON).
# Com OSL_PY_DEBUG=1 o backend se conecta ao depurador do VS Code (porta 5678),
# que deve estar aguardando ("Python: Backend (aguardar Electron)").
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
PY="$ROOT/.venv/bin/python"
if [[ "${OSL_PY_DEBUG:-0}" == "1" ]]; then
  args=()
  for a in "$@"; do [[ "$a" == "-u" ]] || args+=("$a"); done  # PYTHONUNBUFFERED=1 já é definido
  exec "$PY" -m debugpy --connect "127.0.0.1:${OSL_PY_DEBUG_PORT:-5678}" "${args[@]}"
fi
exec "$PY" "$@"
