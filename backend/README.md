# Backend Python do OSLMeter3001A

Sidecar local responsável pelo protocolo serial, ciclos, cálculo, autoteste,
manutenção, SQLite, backups e exportações. O canal com o Electron é JSON-RPC
2.0 em `stdin/stdout`, uma mensagem UTF-8 por linha.

## Execução serial

```powershell
$env:PYTHONPATH = "backend\src"
python -u -m osl_backend --data-dir .runtime --transport serial --port COM7
```

`serial` é o transporte padrão. O processo inicia desconectado e só muda para
conectado após `equipment.connect` abrir a porta e receber o frame de
identificação da leitora. A ausência de resposta gera
`EQUIPMENT_HANDSHAKE_TIMEOUT`.

O Electron sempre inicia este modo. O transporte de memória `simulator` é
mantido exclusivamente como apoio determinístico aos testes automatizados; a
aplicação empacotada não o seleciona nem expõe seus comandos.

Primeiro evento:

```json
{"jsonrpc":"2.0","method":"event","params":{"name":"backend.ready","data":{"api_version":"1.0","transport":"serial"}}}
```

## Métodos RPC expostos pelo Electron

Sem login, só `system.get_status`, `auth.status`, `auth.login`, `auth.verify_mfa`,
`auth.logout` e `cycle.stop` respondem; os demais exigem sessão, e os
administrativos exigem perfil de administrador (`ADMIN_METHODS` em `service.py`).

```text
system.get_status
serial.list_ports
equipment.connect
equipment.disconnect
settings.get
settings.update
auth.status
auth.login
auth.verify_mfa
auth.logout
auth.change_password
users.list
users.create
users.update
users.reset_password
rad.status
rad.sync_now
rad.configure
rad.unlink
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

## Organização

- `service.py`: contrato RPC e orquestração;
- `protocol.py`: parser incremental e frames do OSLMeter;
- `transport.py`: porta serial e transporte determinístico de teste;
- `simulator.py`: motor usado pelo equipamento Tkinter e pelos testes;
- `database.py`: esquema, migração, CRUD, contas, fila de sincronização e backup;
- `auth.py`: sessão, permissões, login local/RAD/offline e sincronização com a API RAD
  (veja [docs/AUTENTICACAO.md](../docs/AUTENTICACAO.md));
- `rad_api.py` e `secret_store.py`: cliente HTTP da plataforma RAD e proteção do token;
- `reporting.py`: exportações XLSX e PDF.

## Testes

```powershell
npm run test:backend
```

Os testes usam diretórios temporários. Eles não alteram o banco do produto.
