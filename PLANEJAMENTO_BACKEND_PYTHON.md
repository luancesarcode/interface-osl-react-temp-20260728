# Planejamento do Backend Python — OSLMeter3001A

## Recomendação

A melhor alternativa para este projeto é:

- Manter Electron + React no frontend.
- Criar um backend Python como processo auxiliar (sidecar).
- Comunicar Electron ↔ Python por JSON-RPC sobre `stdin/stdout`, sem FastAPI inicialmente.
- Usar SQLite local.
- Empacotar o backend com PyInstaller em modo `onedir`.
- Incluir o backend nos recursos do Electron.
- Gerar um único instalador `.exe` com electron-builder/NSIS.

O usuário receberá somente um instalador, sem precisar instalar Python, Java, MySQL ou RXTX.

```mermaid
flowchart LR
    A["React"] --> B["Preload tipado"]
    B --> C["Electron Main"]
    C <-->|"JSON-RPC + eventos"| D["Backend Python"]
    D --> E["pySerial"]
    E --> F["LumiDeteck3001A"]
    D --> G["SQLite"]
    D --> H["Logs, exportações e backups"]
```

## Situação atual

O projeto está tecnicamente preparado para receber essa integração:

- Electron 35 + React 19 + TypeScript.
- `contextIsolation: true` e `nodeIntegration: false`.
- O TypeScript passa sem erros com `npm run lint`.
- O frontend está totalmente simulado: conexão, leituras, CRUD, autoteste e manutenção.
- O Electron atualmente só expõe controles da janela em `src/preload/index.ts`.
- O instalador atual já é um único `.exe` de aproximadamente 89 MB, embora a instalação descompactada tenha aproximadamente 332 MB.
- O empacotamento atual está em `electron-builder.yml`.

Há dois problemas de modelagem que devem ser resolvidos antes do backend:

1. Em `src/renderer/types/ui.ts`, `hp10` e `hp007` representam mSv.
2. No banco e no Java, os mesmos nomes representam contagens brutas inteiras.

O novo contrato deve sempre distinguir:

```text
hp10_counts
hp007_counts
hp10_msv
hp007_msv
baseline_hp10_counts
baseline_hp007_counts
ecc_hp10
ecc_hp007
reader_rcf
```

Também é necessário unificar a conexão serial. Atualmente Leitura, Autoteste e Manutenção mantêm conexões simuladas independentes; no sistema real deve existir exatamente um proprietário da porta: o backend Python.

## Por que não FastAPI agora?

FastAPI + WebSocket funcionaria, mas para uma aplicação exclusivamente desktop acrescentaria:

- Porta TCP local.
- Controle de inicialização e encerramento do servidor.
- Possíveis problemas de firewall.
- Autenticação entre processos.
- CORS e tratamento de reconexão.
- Uma superfície de ataque adicional.

JSON-RPC por `stdin/stdout` entrega chamadas, respostas e eventos em tempo real sem abrir portas. O domínio Python deve permanecer independente do transporte; se no futuro existir dashboard remoto, integração com outro sistema ou várias estações, pode-se adicionar uma camada FastAPI sem reescrever serial, banco ou cálculos.

## Banco recomendado

SQLite é a melhor escolha enquanto cada leitora trabalhar com uma instalação local:

- Não exige servidor ou instalação externa.
- Está disponível pela biblioteca padrão do Python.
- Facilita backup e restauração.
- O benchmark existente atingiu 100 mil registros em 1,75 s, ocupando aproximadamente 21,6 MB.
- É apropriado para armazenamento local de aplicações e equipamentos.

Recomendação técnica:

- SQLite em WAL.
- SQLAlchemy 2 para acesso ao banco.
- Alembic para migrações.
- Transações em cada ciclo/calibração.
- Backup usando a API própria do SQLite.
- Índices por data, dosímetro, leitora e status.

Se várias máquinas precisarem consultar e alterar o mesmo banco simultaneamente pela rede, a recomendação muda para PostgreSQL central. MySQL local com usuário `root/admin`, como no Java, não combina com o objetivo de uma instalação autônoma.

## Contrato inicial

### Comandos do Electron para o Python

```text
system.get_status
serial.list_ports
serial.connect
serial.disconnect
settings.get
settings.update
cycle.start
cycle.stop
cycle.confirm_barcode
autotest.start
maintenance.send_raw
records.query
records.create
records.update
records.delete
export.xlsx
export.pdf
backup.create
```

### Eventos do Python para o Electron

```text
backend.ready
connection.changed
reader.identified
barcode.received
cycle.state_changed
sample.received
cycle.completed
autotest.updated
console.line
fault.raised
```

O `preload` deve expor métodos específicos, nunca um `ipcRenderer.send` genérico.

## Empacotamento em um único EXE

A cadeia recomendada é:

1. Desenvolver o backend com Python 3.12 x64 em ambiente virtual.
2. Gerar `osl-backend.exe` e suas dependências com PyInstaller `onedir`.
3. Copiar essa pasta usando `extraResources` do electron-builder.
4. O processo principal iniciar `resources/backend/osl-backend.exe`.
5. electron-builder gerar um único instalador NSIS.

Não é recomendado usar PyInstaller `onefile` dentro do Electron. Esse formato descompacta suas dependências em uma pasta temporária a cada execução. Como o NSIS já entrega um único arquivo ao usuário, usar `onedir` internamente proporciona inicialização mais rápida e menos problemas com antivírus.

Se for obrigatório executar sem instalar, electron-builder também possui o target `portable`, que gera um único `.exe`. Porém ele trabalha com extração temporária e não tem atualização automática nativa; NSIS deve ser a entrega principal.

Importante: banco, logs e configurações não podem ficar dentro do `.exe`. Devem persistir em algo como:

```text
C:\ProgramData\RADinstruments\OSLMeter3001A\
  database\
  logs\
  backups\
  exports\
```

## Estrutura sugerida

```text
backend/
  pyproject.toml
  src/osl_backend/
    __main__.py
    ipc/
      protocol.py
      dispatcher.py
    domain/
      models.py
      dose.py
      calibration.py
      state_machine.py
    application/
      cycle_service.py
      autotest_service.py
      record_service.py
    infrastructure/
      serial/
        transport.py
        frame_parser.py
        commands.py
      database/
        models.py
        repositories.py
        migrations/
      reporting/
      logging/
  tests/
    unit/
    integration/
    hardware/
```

## Plano de implementação

### 1. Especificação e testes de referência

Extrair casos reais do Java, logs seriais e arquivos de pré/pós-dose. Criar testes de referência para cálculo de dose, status, calibração e ECC/RCF.

### 2. Núcleo Python

Implementar modelos, cálculo de dose e máquina de estados sem banco, Electron ou porta serial.

### 3. Protocolo serial

Implementar parser incremental capaz de tratar frames fragmentados ou vários frames recebidos juntos. Usar pySerial, incluindo detecção por VID/PID quando o adaptador USB for identificado.

### 4. SQLite e migrações

Criar esquema novo, importador dos dados MySQL/arquivos legados, backup e auditoria.

### 5. IPC Electron–Python

Implementar requisições, respostas, eventos, timeout, handshake de versão e encerramento seguro.

### 6. Integração com React

Substituir os timers e fixtures de `src/renderer/app/store.tsx` pelos eventos reais, preservando os cenários simulados apenas no modo de desenvolvimento.

### 7. Funcionalidades administrativas

Implementar configurações, CRUD, autoteste, manutenção, exportação e autenticação. As senhas fixas `"1"` e `"2"` do legado devem ser substituídas por PIN/senha com hash.

### 8. Empacotamento e validação

PyInstaller `onedir` + electron-builder NSIS, assinatura digital e testes em Windows limpo, sem Python/Java/MySQL instalados.

### 9. Testes com hardware

Validar desconexão USB durante ciclo, frames inválidos, timeout, falta de energia, banco indisponível, disco cheio e recuperação após fechamento inesperado.

## Pontos que exigem validação com o equipamento

O código legado em `Programa Antigo em Java/OSLMeter3001A_V3.0/src/Interfaces/telas/TelaLeitura.java` confirma a fórmula e a faixa de calibração, mas alguns comportamentos precisam de teste físico:

- Ordem e temporização exata dos comandos.
- Identificação do chipset USB real: há drivers CP210x, FTDI e Arduino no sistema antigo.
- Taxa real de amostras `A/B`.
- Comportamento quando o código de barras não está cadastrado.
- Saturação, timeout e recuperação mecânica.
- Critério exato para zeramento e descarte.
- Compatibilidade dos resultados com o Java até a última casa exibida.

A migração para Python elimina Java/JDK e RXTX, mas o driver USB/VCP do equipamento ainda poderá ser necessário. Ele só deve ser incluído no instalador depois de identificar VID/PID e confirmar licença e assinatura do driver.

## Decisão final

Arquitetura recomendada:

**Electron + backend Python sidecar + JSON-RPC + SQLite + PyInstaller `onedir` interno + instalador NSIS único.**

