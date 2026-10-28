# Guia de produto, simulador Tkinter e banco SQLite

Este guia descreve a interface do OSLMeter3001A usando o mesmo caminho serial
tanto com o equipamento físico quanto com o equipamento simulado em Tkinter.

## 1. Arquitetura

Em produção:

```text
React
  ↓ API segura do preload
Electron
  ↓ JSON-RPC em stdin/stdout
backend Python
  ↓ pyserial
OSLMeter3001A físico
  ↓
SQLite
```

Na bancada:

```text
React → Electron → backend Python → COM7 ⇄ COM6 → Tkinter
                                      ↓
                                    SQLite
```

- React apresenta os eventos e envia intenções do operador;
- Electron inicia somente o backend Python em modo serial;
- o backend controla protocolo, cálculos, ciclos e persistência;
- o Tkinter é um processo separado que representa o equipamento;
- o Tkinter nunca é iniciado automaticamente pela aplicação;
- dados falsos e temporizadores no renderer não dirigem o fluxo operacional.

## 2. Preparar o ambiente

Pré-requisitos:

- Windows 10 ou posterior;
- Node.js 20 ou posterior;
- Python 3.11 ou posterior;
- par de portas seriais virtuais. Neste projeto: COM6 ⇄ COM7.

Instalação:

```powershell
cd D:\RAD\Interface_OSL_React
npm install
python -m pip install -r backend\requirements.txt
python -m pip install -r simulador\requirements.txt
```

Confirme as portas:

```powershell
python -c "from serial.tools import list_ports; print([(p.device, p.description) for p in list_ports.comports()])"
```

Cada processo deve usar uma ponta diferente do par.

## 3. Executar com o equipamento Tkinter

### Passo 1 — iniciar o equipamento

Abra:

```text
simulador\Executar Simulador OSL.bat
```

O launcher seleciona COM6 e conecta automaticamente. Na janela Tkinter ficam
cenário, seed, velocidade, contagens e a torre de dosímetros. Esses controles
não ficam na aplicação do produto.

Equivalente pelo terminal:

```powershell
python simulador\simulador_osl.py --port COM6 --baud 115200 --auto-connect
```

Escolha a quantidade da torre e clique em **Gerar e carregar IDs**. O simulador
cria IDs determinísticos pela seed, mostra próximo item e item em leitura,
envia o código pela serial e remove um dosímetro após cada ciclo concluído.
O log RX/TX inclui horário no formato `HH:MM:SS.mmm`.

### Passo 2 — iniciar a aplicação

```powershell
npm run dev
```

O Electron inicia:

```text
python -u -m osl_backend --data-dir <userData>\runtime --transport serial --port COM7
```

Isso apenas prepara o backend. Nenhuma porta é aberta até o operador clicar em
**Conectar**.

### Passo 3 — conectar

Na tela **Leitura**:

1. selecione COM7;
2. mantenha 115200 baud;
3. clique em **Conectar**.

O backend abre COM7, envia configuração e consulta de identificação. O estado
só muda para **Conectado** quando chega um frame `#L1%R...&` pela serial.

Se o Tkinter estiver fechado, na porta errada ou sem conexão, a tentativa
expira em quatro segundos. A interface volta para **Desconectado** e mostra o
erro. Portanto, a aplicação não consegue “rodar sozinha”.

## 4. Usar o equipamento físico

1. feche o Tkinter para liberar a bancada;
2. conecte o OSLMeter físico;
3. escolha a porta COM enumerada para o equipamento;
4. mantenha 115200 baud;
5. clique em **Conectar**.

O restante do fluxo é idêntico ao da bancada. Não existe chave de
“modo simulado” no produto.

## 5. Fluxo de leitura

1. conecte e aguarde a identificação da leitora;
2. informe ou mantenha um dosímetro cadastrado;
3. clique em **Iniciar**;
4. acompanhe alimentação, código, HP(10), HP(0,07) e ejeção;
5. quando necessário, o backend comanda zeramento e releitura;
6. ao receber o estado final, o backend calcula e grava a leitura;
7. consulte o registro em **Resultados**.

As etapas só avançam com frames recebidos do equipamento. O React não possui
temporizadores para fabricar conexão, amostras ou conclusão.

## 6. Autoteste e manutenção

O autoteste usa a conexão serial existente e aguarda PMT, LEDs, luz de
referência e motores. Os resultados são classificados e persistidos.

Em **Manutenção**, os frames TX/RX exibidos vêm do backend. Comandos digitados
não recebem respostas simuladas pelo renderer.

Exemplos:

```text
#S1%SC1001&
#S1%SC1010&
#S1%SC1011&
#S1%SC1100&
```

## 7. Configurar o Tkinter

Com o equipamento desconectado na aplicação, selecione na janela Tkinter:

- cenário;
- seed;
- velocidade;
- contagens HP(10);
- contagens HP(0,07).

Exemplos pelo terminal:

```powershell
python simulador\simulador_osl.py --port COM6 --scenario timeout_hp10 --seed 42 --speed 0.2
python simulador\simulador_osl.py --port COM6 --hp10 12000 --hp007 13000
python simulador\simulador_osl.py --list-scenarios
```

## 8. Banco SQLite

No Windows, os dados ficam sob o `userData` do Electron:

```text
<userData>\runtime\
  database\
    oslmeter.sqlite3
  backups\
  exports\
  logs\
    osl-backend.log
```

Credencial administrativa inicial:

```text
usuário: admin
senha:   rad3001
```

A senha é armazenada com PBKDF2-HMAC-SHA256. O banco inclui configurações,
dosímetros, leitoras, leituras, autotestes, usuários e auditoria.

Se `oslmeter.sqlite3` não existir, o backend copia de forma não destrutiva um
banco de nome anterior encontrado no mesmo diretório. A origem não é apagada.

## 9. Backup, exportação e pesquisa

- **Backup** usa a API de backup do SQLite;
- **Exportar** gera XLSX ou PDF;
- **Resultados** consulta dados reais pelo backend;
- alterações cadastrais são transações reais e geram auditoria.

Antes de copiar manualmente o banco, feche a aplicação.

## 10. Diagnóstico

Se não conectar:

1. confirme Tkinter em COM6 e aplicação em COM7;
2. não use a mesma ponta nos dois processos;
3. confirme 115200 baud;
4. verifique se outro processo ocupa uma das portas;
5. leia `runtime\logs\osl-backend.log`;
6. confirme o frame de identificação no log do Tkinter;
7. feche e reabra a aplicação após alterar o processo principal.

Para validar isoladamente sem abrir porta:

```powershell
npm run lint
npm run test:backend
npm run test:simulator
npm run build:renderer
npm run build:electron
```

Para iniciar o Tkinter sem janela:

```powershell
python simulador\simulador_osl.py --headless --port COM6 --quantity 10
```
