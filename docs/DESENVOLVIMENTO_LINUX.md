# Desenvolvimento e depuração no Linux (VS Code)

O projeto foi escrito para Windows (COM6 ⇄ COM7). No Linux, o par de portas
é criado pelo `socat`:

```text
simulador → /tmp/ttyOSL6  ⇄  /tmp/ttyOSL7 ← backend do aplicativo
```

## Preparação (uma vez)

```bash
npm install
npm install-scripts approve electron esbuild   # npm 12 bloqueia postinstall
uv venv .venv && uv pip install --python .venv/bin/python \
  -r backend/requirements.txt -r simulador/requirements.txt debugpy
```

Se `electron .` reclamar de "failed to install correctly" (o extract-zip
falha no Node 26), extraia manualmente:

```bash
rm -rf node_modules/electron/dist
unzip -q ~/.cache/electron/*/electron-v35.7.5-linux-x64.zip -d node_modules/electron/dist
printf electron > node_modules/electron/path.txt
```

## Depurar no VS Code (Executar e Depurar / F5)

| Configuração | O que depura |
|---|---|
| **OSL: Bancada completa (Simulador + App + Backend)** | Tudo: simulador Tkinter, processo main do Electron, React e backend Python |
| **OSL: App completo + Backend Python** | Electron + React + backend (use com equipamento físico ou simulador já aberto) |
| **OSL: App completo (Electron + React)** | Só a parte TypeScript |
| **Python: Simulador OSL (Tkinter)** | Só o simulador |
| **Python: Testes do backend** | `unittest` com breakpoints |

As tarefas `osl: preparar app` sobem automaticamente o par serial, o Vite e
compilam o main/preload com sourcemaps.

O backend é iniciado pelo Electron; com `OSL_PY_DEBUG=1`,
`scripts/linux/python-backend.sh` o executa via `debugpy --connect`, e o
VS Code fica aguardando em `127.0.0.1:5678` ("Python: Backend (aguardar Electron)").

`OSL_EXTRA_SERIAL_PORTS` adiciona portas que o pyserial não detecta (como os
links do socat) à lista de portas do aplicativo.

Login inicial: `admin` / `rad3001` (troca de senha obrigatória). Os dados de
desenvolvimento ficam em `~/.config/interface-osl-react/runtime/`.
