# OSLMeter3001A — Electron, React e backend Python

Aplicação desktop da RADinstruments para leitura OSL. A interface Electron/React usa um backend Python local por JSON-RPC em `stdin/stdout`. O mesmo backend trabalha com a porta serial física ou com um simulador interno determinístico.

## Modos

- **Demonstração:** não precisa de hardware nem de porta COM virtual. Usa todo o backend, o contrato IPC e o SQLite real, gravando em `osl_demo.sqlite3`.
- **Hardware:** usa `pyserial` em 115200 8N1. O backend é o único proprietário da porta.
- **Mock visual:** disponível somente ao abrir o renderer fora do Electron em desenvolvimento. Serve para componentes e não substitui a demonstração integrada.

Os bancos de demonstração e produção são separados.

## Desenvolvimento

Pré-requisitos:

- Node.js compatível com o projeto;
- Python 3.12 x64;
- `pyserial`.

Instale as dependências:

```powershell
npm install
python -m pip install -r backend\requirements.txt
```

Inicie a aplicação:

```powershell
npm run dev
```

O Electron inicia automaticamente:

```text
python -u -m osl_backend --mode demo
```

Não é necessário iniciar o backend em outro terminal. Para depuração isolada:

```powershell
npm run dev:backend
```

## Testes

```powershell
npm test
```

Comandos individuais:

```powershell
npm run lint
npm run test:backend
npm run test:simulator
npm run build:renderer
npm run build:electron
```

A suíte cobre cálculo de dose, status, parser fragmentado/concatenado, ruído, SQLite, backup, autenticação com hash, JSON-RPC, comandos técnicos do Kivy, ciclo completo, zeramento, timeout e autoteste.

## Simulador

O simulador de bancada está em [`simulacao`](simulacao). Ele e o modo demonstração interno compartilham o mesmo motor.

GUI:

```powershell
python simulacao\simulador_osl.py
```

Autoteste:

```powershell
python simulacao\simulador_osl.py --self-test
```

Lista de cenários:

```powershell
python simulacao\simulador_osl.py --list-scenarios
```

Para testar por COM virtual, configure um par como `COM5 <-> COM6`, execute o simulador em uma ponta e selecione a outra no modo Hardware.

## Dados locais

Em desenvolvimento pelo Electron:

```text
%APPDATA%\interface-osl-react\runtime\
  database\
    osl_demo.sqlite3
    osl_production.sqlite3
  logs\
  backups\
  exports\
```

O diretório pode ser substituído com `OSL_DATA_DIR` ao executar o backend isoladamente.

Credencial inicial da demonstração:

```text
usuário: admin
senha:   demo3001
```

A senha não é armazenada em texto: o backend usa PBKDF2-HMAC-SHA256 com salt e auditoria de sucesso/falha.

## Build Windows

O backend é empacotado com PyInstaller em `onedir` e incluído nos recursos do Electron:

```powershell
npm run build
```

Etapas isoladas:

```powershell
npm run build:backend
npm run build:electron
npm run build:renderer
npx electron-builder --config electron-builder.yml
```

O instalador NSIS é criado em `release`. Python não é necessário na máquina de destino.

## Referências técnicas

- `PLANEJAMENTO_BACKEND_PYTHON.md` — decisão arquitetural.
- `ESCOPO_DO_PROJETO.md` — protocolo, banco e fórmula.
- `Interface de Desenvolvimento\Interface_Leitora_python` — comportamento serial técnico do Kivy.
- `Interface de Desenvolvimento\Firmware_Mega_2560_Controlador_V44-main` — comandos do firmware.
- `Programa Antigo em Java` — fluxo automático legado.

