# OSLMeter3001A

Aplicação desktop da RADinstruments para operar o leitor OSLMeter3001A,
processar torres de dosímetros, executar autotestes, configurar o equipamento
e manter o histórico técnico e dosimétrico.

O produto usa React na interface, Electron como aplicação desktop e um backend
Python responsável pela porta serial, regras de negócio, banco de dados e
relatórios.

## Arquitetura

Com o equipamento físico:

```text
React → preload seguro → Electron → JSON-RPC → backend Python
                                              ├─ porta serial → OSLMeter3001A
                                              └─ SQLite
```

Na bancada de desenvolvimento:

```text
React → Electron → backend Python → COM7 ⇄ COM6 → simulador Tkinter
                              └───────────────→ SQLite
```

- O renderer React não acessa diretamente Node.js, a serial ou o banco.
- O preload expõe somente o contrato definido em `src/shared`.
- O Electron inicia e supervisiona o backend Python.
- O backend valida o protocolo, controla o ciclo e persiste os resultados.
- O simulador é um processo externo e nunca é iniciado pelo produto.

## Áreas da aplicação

### Leitura

Tela operacional principal. Permite conectar à porta serial, escolher o modo e
iniciar ou interromper o processo.

No modo **Automático**, um único clique em **Iniciar** processa todos os
dosímetros existentes na torre. O processo permanece ativo ao trocar de tela e
exibe uma mensagem quando o lote termina. As etapas só avançam a partir dos
frames recebidos do equipamento.

### Resultados

Consulta leituras, fundos, dosímetros, leitoras e autotestes persistidos no
banco. Inclui pesquisa, ordenação, paginação, cadastro dos itens permitidos,
exportação XLSX, relatório PDF e backup.

### Autoteste

Executa o diagnóstico do leitor conectado e acompanha PMT, LEDs, luz de
referência e motores. O resultado é classificado e registrado para auditoria.

### Configurações

Área administrativa para tempos de leitura e zeramento, potência dos LEDs,
ganho do PMT, modo e nome do preset. A interface mostra o comando que será
enviado ao equipamento antes da aplicação das alterações.

### Manutenção

Console técnico RX/TX com filtros, envio manual de comandos e acesso ao
protocolo. O histórico é global: não é perdido ao navegar para outra tela. O
log visível pode ser copiado, limpo ou exportado em arquivo `.log`.

### Login e Conta e acesso

O aplicativo abre na tela de login. Contas locais entram com usuário e senha;
contas da plataforma RAD entram com o e-mail e, quando liberadas por um
administrador da estação, enviam as leituras para api.radinstruments.com.br.
Configurações, Manutenção, cadastros e usuários são restritos a
administradores. Em uma base nova, a credencial inicial é `admin` / `rad3001`,
e a troca da senha é obrigatória no primeiro acesso. Detalhes em
[docs/AUTENTICACAO.md](docs/AUTENTICACAO.md).

### Controles globais

A barra lateral reúne tema, som, informações do produto, Conta e acesso e o
botão de sair.

## Mapa do projeto

| Área | Responsabilidade |
|---|---|
| `src/main/` | Processo principal do Electron, janela, IPC e supervisão do backend |
| `src/preload/` | Ponte segura entre renderer e Electron |
| `src/shared/` | Contratos TypeScript compartilhados entre processos |
| `src/renderer/app/` | Rotas, estado global e tradução dos eventos do backend |
| `src/renderer/components/` | Componentes visuais reutilizáveis e estrutura da aplicação |
| `src/renderer/features/` | Telas de login, Leitura, Resultados, Autoteste, Configurações, Manutenção e Conta |
| `src/renderer/content/` | Textos em português, inglês e espanhol |
| `src/renderer/lib/` | Cliente do backend, dados do equipamento, formatação e utilitários |
| `src/renderer/styles/` | Tokens, temas, superfícies e estilos globais |
| `src/renderer/public/` | Imagens e ícone empacotados com a interface |
| `backend/src/osl_backend/` | Backend Python, protocolo, serial, domínio, banco e relatórios |
| `backend/tests/` | Testes unitários e de integração do backend |
| `simulador/` | Equipamento de bancada em Tkinter e modo headless |
| `firmware/` | Firmware do Arduino Mega 2560 (controlador e simulador); compilado pelo `platformio.ini` |
| `scripts/` | Empacotamento do backend |
| `tools/benchmarks/` | Benchmarks opcionais de SQLite e MySQL e o schema MySQL legado |
| `docs/` | Guias de operação, protocolo serial, autenticação e MySQL |

### Backend Python

| Arquivo | Função |
|---|---|
| `service.py` | Métodos RPC, eventos e orquestração dos ciclos |
| `protocol.py` | Parser incremental e construção de frames seriais |
| `transport.py` | Transporte serial e transporte determinístico de teste |
| `domain.py` | Cálculo de dose e classificação dos resultados |
| `database.py` | Schema SQLite, CRUD, contas, auditoria, fila de sincronização e backup |
| `auth.py` | Sessão, login local/RAD/offline e sincronização com a API RAD |
| `rad_api.py` | Cliente HTTP da plataforma RAD |
| `secret_store.py` | Proteção do token da API com DPAPI |
| `reporting.py` | Geração de XLSX e PDF |
| `simulator.py` | Motor compartilhado pelo Tkinter e pelos testes |
| `__main__.py` | Entrada do processo JSON-RPC |

### Renderer React

`src/renderer/features` é organizado por função de negócio:

- `reading/`: fluxo, progresso, medições, tabela recente e conclusão do lote;
- `results/`: consultas, formulários, detalhes e exportações;
- `diagnostics/`: autoteste;
- `settings/`: parâmetros do equipamento;
- `maintenance/`: console serial e protocolo;
- `auth/`: tela de login, autenticação em duas etapas, troca de senha e áreas restritas;
- `account/`: Conta e acesso (minha conta, integração RAD e usuários);
- `about/`: informações do produto.

## Preparar o ambiente

Requisitos:

- Windows 10 ou posterior;
- Node.js 20 ou posterior;
- Python 3.11 ou posterior;
- par de portas virtuais para usar o simulador, por exemplo COM6 ⇄ COM7.

Instalação:

```powershell
npm install
python -m pip install -r backend\requirements.txt
python -m pip install -r simulador\requirements.txt
```

## Executar na bancada

1. Abra `simulador\Executar Simulador OSL.bat`.
2. Confirme que o simulador está conectado à COM6.
3. Execute `npm run dev`.
4. Na tela Leitura, selecione COM7 e 115200 baud.
5. Clique em **Conectar** e depois em **Iniciar**.

COM6 e COM7 são apenas um exemplo; cada processo deve usar uma ponta diferente
do par. Para alterar a porta inicial do backend:

```powershell
$env:OSL_SERIAL_PORT = "COM9"
npm run dev
```

O simulador pode criar de 1 a 500 IDs e uma proporção configurável de perfis
`Ready to Use` e `Need to Erase`. Consulte [simulador/README.md](simulador/README.md).

## Executar com o equipamento físico

1. Feche o simulador para liberar a bancada.
2. Conecte e ligue o OSLMeter3001A.
3. Execute `npm run dev`.
4. Selecione a porta física e mantenha 115200 baud.
5. Aguarde a identificação do leitor antes de iniciar.

A aplicação só exibe **Conectado** depois de receber a identificação pela
serial. Abrir uma porta sem resposta não é considerado conexão válida.

## Comandos de desenvolvimento

| Comando | Finalidade |
|---|---|
| `npm run dev` | Inicia Vite e Electron em desenvolvimento |
| `npm run dev:renderer` | Inicia somente a interface web |
| `npm run dev:backend` | Inicia somente o backend serial na COM7 |
| `npm run lint` | Verifica TypeScript sem emitir arquivos |
| `npm run test:backend` | Executa testes Python do backend |
| `npm run test:simulator` | Executa o autoteste do motor sem abrir uma COM |
| `npm test` | Executa lint e todos os testes |
| `npm run build:renderer` | Compila somente o renderer |
| `npm run build:electron` | Compila processo principal e preload |
| `npm run build:backend` | Empacota o backend Python |
| `npm run build` | Gera backend, aplicação e instalador Windows |

## Dados e arquivos gerados

No aplicativo instalado, os dados ficam em:

```text
<Electron userData>\runtime\
  database\oslmeter.sqlite3
  backups\
  exports\
  logs\osl-backend.log
```

Durante o desenvolvimento, `.runtime/` pode conter bancos e registros locais.
Não apague essa pasta sem confirmar que os dados podem ser descartados.

As pastas abaixo são artefatos regeneráveis e ficam fora do Git:

- `dist/` e `dist-electron/`: JavaScript compilado;
- `backend/build/` e `backend/dist/`: saída do PyInstaller;
- `release/`: instalador e aplicação desempacotada;
- `__pycache__/`: bytecode Python;
- `.pio/`: compilação do firmware pelo PlatformIO;
- `.runtime-test/` e `tools/benchmarks/bench_output/`: dados de teste.

`node_modules/` também não é versionada, mas deve ser mantida no computador de
desenvolvimento enquanto o projeto estiver em uso.

## Validação

Antes de entregar uma alteração:

```powershell
npm run lint
npm run test:backend
npm run test:simulator
npm run build:renderer
npm run build:electron
```

Os testes não precisam do equipamento físico e usam diretórios temporários.
Depois disso, valide conexão, ciclo completo e parada segura na bancada.

## Documentação complementar

- [Login, usuários e integração RAD](docs/AUTENTICACAO.md)
- [Guia do simulador, equipamento e SQLite](docs/GUIA_SIMULADOR_E_BANCO.md)
- [Protocolo serial e regras de cálculo](docs/PROTOCOLO_E_REGRAS.md)
- [Guia de migração para MySQL](docs/GUIA_MYSQL.md)
- [Backend Python](backend/README.md)
- [Benchmarks de banco](tools/benchmarks/README.md)

## Build Windows

O comando abaixo gera o executável do backend, a aplicação Electron e o
instalador NSIS em `release/`:

```powershell
npm run build
```

Não use esse comando quando quiser apenas validar código. Para validação sem
gerar instalador, use os comandos da seção **Validação**.
