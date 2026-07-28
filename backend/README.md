# Backend Python

O backend é um sidecar local sem servidor HTTP. Cada linha de `stdin` contém uma requisição JSON-RPC 2.0 e cada linha de `stdout` contém uma resposta ou evento. Logs nunca são enviados em `stdout`.

## Execução isolada

```powershell
$env:PYTHONPATH = "backend\src"
python -u -m osl_backend --data-dir .runtime --mode demo
```

Primeira mensagem:

```json
{"jsonrpc":"2.0","method":"event","params":{"name":"backend.ready","data":{"api_version":"1.0"}}}
```

Exemplo de requisição:

```json
{"jsonrpc":"2.0","id":1,"method":"system.get_status","params":{}}
```

## Métodos

```text
system.get_status
system.set_mode
serial.list_ports
serial.connect
serial.disconnect
settings.get
settings.update
auth.login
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
demo.list_scenarios
demo.set_scenario
demo.reset
```

## Serial

O driver reproduz o comportamento confirmado na interface Kivy:

- 115200 baud;
- 8 bits;
- sem paridade;
- 1 stop bit;
- sem flow control;
- timeout de leitura de 50 ms;
- frames ASCII terminados em `&`;
- configuração inicial `#S1%M1G4L03000P4Z05000Q4&`.

Também são aceitos os comandos técnicos:

```text
#S1%SC1001&  leitura técnica
#S1%SC1010&  parada técnica
#S1%SC1011&  zeramento técnico
#S1%SC1100&  LED técnico
```

O parser aceita frames fragmentados, concatenados e ruído entre frames.

## Testes

```powershell
npm run test:backend
```

Os testes usam diretórios temporários e não acessam o banco do usuário.

