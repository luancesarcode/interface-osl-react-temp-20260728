# Prompt de implementação — backend Python, integração Electron/React e simulador OSL

Você é o agente responsável por transformar a interface OSLMeter3001A existente em uma aplicação desktop funcional, integrada a um backend Python local, sem remover a possibilidade de demonstração e de testes sem o equipamento físico.

Trabalhe diretamente no repositório:

```text
D:\RAD\Interface_OSL_React
```

Implemente o backend, a integração com o Electron/React e a evolução do simulador. Não entregue apenas análise, pseudocódigo ou um novo planejamento: faça as alterações, execute testes, corrija os problemas encontrados e deixe o projeto utilizável.

## 1. Fonte principal obrigatória

Antes de alterar qualquer arquivo, leia integralmente:

```text
D:\RAD\Interface_OSL_React\PLANEJAMENTO_BACKEND_PYTHON.md
```

Esse documento é a decisão arquitetural principal e deve ser seguido. A solução esperada é:

```text
React
  ↕ API tipada do preload
Electron Main
  ↕ JSON-RPC por stdin/stdout
Backend Python sidecar
  ↕
Domínio + SQLite + porta serial real ou equipamento simulado
```

Não substitua essa arquitetura por FastAPI, servidor HTTP, WebSocket ou porta TCP local, salvo se houver uma impossibilidade técnica comprovada e documentada. Não exija Python, Java ou MySQL instalados na máquina do usuário final.

Também leia, conforme necessário:

```text
D:\RAD\Interface_OSL_React\ESCOPO_DO_PROJETO.md
D:\RAD\Interface_OSL_React\AGENTE.md
D:\RAD\Interface_OSL_React\src
D:\RAD\Interface_OSL_React\Programa Antigo em Java
D:\RAD\Interface_OSL_React\BD
D:\RAD\Interface_OSL_React\simulacao
D:\RAD\Interface_OSL_React\Interface de Desenvolvimento\Interface_Leitora_python
D:\RAD\Interface_OSL_React\Interface de Desenvolvimento\Firmware_Mega_2560_Controlador_V44-main
C:\OSLMeter3001A_V3.0
```

Use o sistema Java, o firmware, a interface Python de desenvolvimento, os logs e os arquivos de teste como fontes de referência do protocolo e da lógica. Não copie a interface Kivy para o produto React. Quando houver divergência entre fontes, registre a divergência, crie um teste que a exponha e priorize evidência de hardware/log real. Não invente silenciosamente um comportamento do equipamento.

## 2. Resultado final esperado

Ao concluir, a aplicação deverá:

1. continuar com a interface Electron + React atual;
2. iniciar e encerrar automaticamente o backend Python como processo auxiliar;
3. comunicar-se com ele por JSON-RPC 2.0 em mensagens JSON delimitadas por linha em `stdin/stdout`;
4. operar com a leitora física por `pyserial`;
5. operar em modo demonstração sem hardware, passando pelo mesmo backend, mesmos serviços, mesmo contrato e mesmas telas;
6. persistir configurações, cadastros, leituras, autotestes e auditoria em SQLite;
7. permitir consulta, criação, edição e exclusão controlada dos dados apresentados na interface;
8. executar leitura, zeramento, calibração, autoteste e manutenção de acordo com as capacidades reais confirmadas;
9. exportar dados e criar backup;
10. manter a UI responsiva diante de timeout, falha serial, encerramento do backend e falhas simuladas;
11. gerar um instalador Windows único, sem dependências externas de runtime;
12. possuir testes automatizados do domínio, protocolo, banco, IPC e principais fluxos end-to-end.

Não considere concluído se a UI continuar sendo alimentada apenas pelos timers e fixtures atuais.

## 3. Modos de execução obrigatórios

Implemente três conceitos distintos. Não misture seus dados ou responsabilidades.

### 3.1 Modo hardware

- Usa o backend Python real e o adaptador `pyserial`.
- O backend é o único proprietário da porta serial.
- Leitura, Autoteste e Manutenção compartilham uma única sessão serial e um único estado de conexão.
- A UI nunca abre a COM diretamente.
- O backend lista portas, conecta, desconecta e publica mudanças de estado.
- Desconexão USB, porta ocupada e perda de comunicação devem produzir erros estruturados e permitir recuperação segura.

### 3.2 Modo demonstração end-to-end

- Deve ser selecionável de forma clara na aplicação e ficar visualmente identificado como **DEMONSTRAÇÃO**.
- Usa o mesmo processo Python, JSON-RPC, regras de negócio, repositórios, eventos e componentes React do modo hardware.
- Troca somente o adaptador de equipamento por um transporte simulado.
- Usa banco próprio, por exemplo `osl_demo.sqlite3`, para nunca misturar registros demonstrativos com registros reais.
- Deve possuir dados iniciais reproduzíveis e opção de restaurar a base da demonstração.
- Deve permitir executar ciclos completos, CRUD, autoteste, manutenção permitida, exportação e backup.
- Deve funcionar mesmo sem portas COM virtuais instaladas. A porta virtual pode continuar disponível para testes de compatibilidade, mas não pode ser requisito do modo demonstração interno.
- A troca entre hardware e demonstração exige ciclo parado e desconexão segura.

### 3.3 Cenários visuais de desenvolvimento

- Preserve o seletor de cenários e os fixtures atuais quando úteis para desenvolvimento isolado de componentes.
- Eles devem ser habilitados apenas em desenvolvimento e nunca aparecer na build de produção.
- Não use esses fixtures como implementação do modo demonstração.

Centralize a seleção do modo em uma configuração explícita, validada e observável. Evite condicionais espalhadas pela UI.

## 4. Organização do backend

Crie um pacote Python moderno, preferencialmente em:

```text
backend/
  pyproject.toml
  src/osl_backend/
    __main__.py
    ipc/
    domain/
    application/
    infrastructure/
      serial/
      simulator/
      database/
      reporting/
      logging/
  tests/
    unit/
    integration/
    contract/
    e2e/
```

Use Python 3.12 x64. Separe domínio, casos de uso e infraestrutura para que a lógica de dose e a máquina de estados não dependam de Electron, SQLite nem `pyserial`.

Requisitos mínimos:

- tipagem Python;
- configuração validada;
- logs rotativos em arquivo;
- erros de domínio e de transporte estruturados;
- encerramento gracioso;
- cancelamento e timeout explícitos;
- nenhuma operação serial ou de banco bloqueando o loop do protocolo;
- testes com relógio, aleatoriedade e caminhos de arquivos controláveis;
- migrações versionadas;
- caminhos de dados compatíveis com desenvolvimento, instalação NSIS e modo portátil.

Em produção, armazene banco, configurações, logs, backups e exportações fora da pasta de instalação, em diretório persistente apropriado, conforme `PLANEJAMENTO_BACKEND_PYTHON.md`.

## 5. Contrato JSON-RPC e gerenciamento do processo

Implemente um contrato versionado e documentado. Comece com os comandos e eventos definidos em `PLANEJAMENTO_BACKEND_PYTHON.md`:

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

Eventos mínimos:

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

Amplie o contrato somente quando necessário e mantenha compatibilidade/versionamento.

Regras:

- `stdout` do backend é exclusivo para mensagens do protocolo;
- logs e diagnósticos vão para `stderr` e arquivo, nunca como `print` acidental em `stdout`;
- cada requisição possui ID, timeout, resposta ou erro JSON-RPC;
- eventos usam uma convenção documentada e são validados nos dois lados;
- faça handshake de versão e capabilities;
- inclua correlação entre ciclo, amostras, eventos e registro persistido;
- respostas e eventos devem usar nomes estáveis em `snake_case`;
- datas devem ser ISO 8601 com fuso ou UTC claramente definido;
- contagens são inteiros não negativos;
- dose é número finito em mSv;
- erros devem ter código estável, mensagem para o usuário e detalhes técnicos seguros;
- eventos atrasados de um ciclo cancelado não podem atualizar um ciclo novo.

No Electron Main:

- inicie `python -m osl_backend` em desenvolvimento;
- inicie o executável empacotado em produção;
- detecte `backend.ready`;
- trate falha de inicialização, saída inesperada, processo travado e encerramento da aplicação;
- encerre o sidecar sem deixar processo órfão;
- implemente política limitada de reinicialização, sem loop infinito;
- não use `shell: true`;
- valide caminhos e argumentos;
- não exponha Node.js ao renderer.

No preload:

- exponha uma API pequena e tipada por método;
- não exponha `ipcRenderer.send`, `invoke` ou listener genérico;
- devolva funções de cancelamento para assinaturas de eventos;
- mantenha `contextIsolation: true` e `nodeIntegration: false`;
- atualize as declarações TypeScript globais.

## 6. Contrato de dados e cálculo

Resolva obrigatoriamente a ambiguidade histórica entre contagem e dose. Use nomes explícitos em Python, JSON, TypeScript, SQLite, exportações e testes:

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

Não use `hp10` ou `hp007` isoladamente em novos contratos quando a unidade não estiver evidente.

Preserve no registro da leitura um snapshot de todos os fatores usados no cálculo. Recalcular no futuro não pode alterar silenciosamente o resultado histórico.

Extraia casos reais do Java, do banco e dos logs para testes dourados de:

- fórmula da dose;
- arredondamento e casas exibidas;
- status `Ready to Use` e `Need to Erase`;
- linha de base;
- ECC;
- RCF;
- calibração;
- saturação;
- leituras inválidas ou incompletas.

Qualquer divergência numérica com o sistema legado deve ser quantificada e documentada.

## 7. SQLite, migrações e segurança dos dados

Use SQLite em WAL, SQLAlchemy 2 e Alembic, conforme o planejamento.

Modele no mínimo:

- leitores;
- dosímetros;
- ciclos/leituras;
- amostras ou dados brutos necessários para rastreabilidade;
- snapshots de cálculo;
- parâmetros/configurações;
- resultados de autoteste;
- usuários/credenciais locais, se a autenticação da interface for mantida;
- auditoria de alterações administrativas;
- versão do esquema.

Requisitos:

- transação por ciclo e por operação administrativa;
- índices para data, dosímetro, leitora e status;
- paginação, filtros e ordenação no backend;
- integridade referencial;
- datas e unidades explícitas;
- backup consistente pela API do SQLite;
- restauração somente com validação e confirmação apropriadas;
- política definida para exclusão lógica ou física;
- importador separado e idempotente para dados legados, se os dados disponíveis permitirem;
- nunca usar usuário `root/admin` ou depender de MySQL local;
- substituir senhas fixas do legado por hash forte com salt;
- não registrar senhas, PINs nem dados sensíveis nos logs.

Antes de qualquer migração destrutiva, crie backup. Nunca apague dados do usuário para fazer um teste.

## 8. Integração da interface React

Preserve o design e os componentes atuais. Faça uma integração progressiva, evitando reescrever a interface sem necessidade.

Substitua os timers/fixtures de negócio de `src/renderer/app/store.tsx`, `AutotestPage.tsx` e `MaintenancePage.tsx` por comandos e eventos reais do backend nos modos hardware e demonstração.

Crie uma camada clara de acesso ao backend, por exemplo serviços/adapters e um provider/hook, para que componentes não chamem IPC diretamente.

Mapeie os eventos do protocolo para o estado visual da aplicação:

```text
estado do equipamento/backend
  → estado de domínio no frontend
  → ReadingStage e mensagens apresentadas
```

A UI deve:

- mostrar inicialização do backend separadamente da conexão com a leitora;
- listar e selecionar portas;
- conectar e desconectar;
- indicar modo hardware ou demonstração;
- iniciar, parar e acompanhar o ciclo;
- confirmar ou rejeitar código de barras quando o fluxo real exigir;
- apresentar contagens brutas e doses sem misturar unidades;
- receber resultados persistidos do backend;
- atualizar Resultados por consulta/paginação real;
- executar CRUD com validação e mensagens de erro;
- acompanhar o autoteste por eventos;
- mostrar o console técnico com RX/TX e significado;
- bloquear comandos incompatíveis com o estado atual;
- recuperar o estado com `system.get_status` após recarregar a janela;
- remover corretamente todos os listeners ao desmontar componentes;
- não simular sucesso quando o backend respondeu erro.

Não permita `maintenance.send_raw` no modo demonstração se ele puder escapar para hardware real. No modo hardware, proteja comandos perigosos por autenticação, confirmação e lista de permissões quando aplicável.

## 9. Evolução obrigatória do simulador

O simulador atual está em:

```text
D:\RAD\Interface_OSL_React\simulacao
```

Ele já possui GUI Tkinter, comunicação serial 115200 8N1, frames terminados em `&`, fluxo básico de leitura/zeramento, autoteste simples e monitor RX/TX. Preserve o que funciona, mas refatore-o para ser reutilizável pelo backend e realmente testar a interface.

Separe:

```text
motor determinístico da máquina
adaptador serial virtual
adaptador interno do modo demonstração
CLI headless para testes
GUI de bancada
catálogo de cenários
injeção de falhas
registro/reprodução de sessões
```

O motor da máquina não deve depender de Tkinter. A GUI e o backend devem poder usar o mesmo motor.

Implemente no simulador:

- seed configurável e resultados reproduzíveis;
- velocidade configurável;
- cenários nomeados carregáveis por JSON/YAML ou estrutura equivalente validada;
- execução headless;
- linha de comando documentada, incluindo modo, cenário, seed, velocidade, porta e baud rate;
- ciclo normal completo;
- modo de leitura, zeramento e calibração que forem confirmados pelas fontes;
- barcode cadastrado e não cadastrado;
- confirmação e rejeição do barcode;
- valores configuráveis de HP(10), HP(0,07), baseline, ECC e RCF quando pertencentes à camada correta;
- autoteste aprovado, com alerta e reprovado;
- falha mecânica em fases selecionáveis;
- timeout em fases selecionáveis;
- desconexão no meio do ciclo;
- atraso e jitter;
- frame fragmentado em vários blocos;
- vários frames concatenados na mesma leitura;
- frame duplicado;
- frame perdido;
- frame corrompido;
- frame desconhecido;
- ruído antes/depois de um frame;
- valores limite, saturação e contagens anormais;
- parada solicitada em cada fase;
- reinício após falha;
- monitor RX/TX com timestamp e significado;
- exportação do histórico da sessão em formato legível e JSONL;
- gravação e reprodução de sessões reais devidamente anonimizadas;
- botão/ação para restaurar perfil padrão;
- estado atual e próxima ação esperada visíveis na GUI.

As falhas devem ser acionáveis individualmente e também por cenários prontos. Inclua pelo menos:

```text
normal
normal_rapido
precisa_zerar
somente_zeramento
barcode_desconhecido
autoteste_alerta
autoteste_falha
falha_mecanica
timeout_hp10
timeout_hp007
desconexao_durante_ciclo
frames_fragmentados
frames_concatenados
frame_corrompido
saturacao
```

O simulador deve validar tanto o parser incremental quanto a máquina de estados. Não assuma que cada chamada de leitura serial contém exatamente um frame.

Mantenha a compatibilidade com a porta virtual e com o Java legado quando isso não conflitar com evidência mais recente. Atualize:

```text
D:\RAD\Interface_OSL_React\simulacao\README.md
D:\RAD\Interface_OSL_React\simulacao\requirements.txt
D:\RAD\Interface_OSL_React\simulacao\Executar Simulador OSL.bat
```

Se criar novos launchers, eles devem usar caminhos relativos ao próprio projeto e exibir erros úteis.

## 10. Protocolo serial

Implemente parser incremental testável, com buffer limitado e recuperação após dados inválidos.

Requisitos:

- ASCII;
- frames `#S1%...&` e `#L1%...&`;
- 115200, 8N1 por padrão;
- zero, um ou vários frames por bloco recebido;
- frames divididos entre vários blocos;
- descarte controlado de ruído;
- tamanho máximo;
- timeout;
- validação por tipo e comprimento;
- mensagens desconhecidas registradas sem derrubar o backend;
- tabela central de comandos, respostas, códigos de informação e seus significados;
- nenhum comando de hardware criado apenas para satisfazer a UI;
- testes a partir de frames reais do firmware, Java, logs e simulador.

O backend deve ser o único dono da serial. Nunca mantenha conexões independentes por tela.

## 11. Testes e validação

Crie e execute testes proporcionais ao risco.

### Backend

- unidade: dose, status, validações e máquina de estados;
- parser: fragmentação, concatenação, ruído, corrupção e limites;
- banco: CRUD, transação, migração, concorrência esperada e backup;
- contrato: schemas de todas as requisições, respostas, eventos e erros;
- processo: handshake, timeout, cancelamento e encerramento;
- simulador: todos os cenários obrigatórios com seed fixa;
- integração: ciclo completo em modo demonstração com registro no SQLite;
- recuperação: backend reiniciado, ciclo interrompido e evento atrasado.

### Frontend/Electron

- TypeScript e lint;
- testes da camada de serviço e do reducer/store;
- listeners não duplicados;
- mapeamento de eventos para `ReadingStage`;
- tratamento de indisponibilidade e erros do backend;
- fluxo end-to-end de conexão, leitura, resultados, autoteste e parada;
- garantia de que a build de produção não exibe o seletor de mocks;
- garantia de que dados de demonstração não aparecem no banco real.

### Validação manual

Documente um roteiro curto para:

1. iniciar em demonstração sem hardware;
2. executar ciclo normal;
3. executar cenário que precisa zerar;
4. interromper ciclo;
5. simular timeout;
6. simular desconexão;
7. executar autoteste;
8. consultar e exportar registros;
9. reiniciar a aplicação e confirmar persistência;
10. conectar ao simulador externo por porta virtual;
11. conectar ao hardware real quando disponível.

Use diretórios temporários para testes. Não altere o banco real nem arquivos reais do usuário.

## 12. Empacotamento

Prepare:

- backend com PyInstaller em `onedir`;
- inclusão em `extraResources` do electron-builder;
- resolução correta do executável em desenvolvimento e produção;
- instalador NSIS único;
- banco/logs/configurações fora da pasta instalada;
- script reproduzível para build completa;
- mensagem clara quando o backend empacotado estiver ausente ou incompatível;
- teste em caminho contendo espaços;
- teste em Windows sem Python, Java e MySQL, quando o ambiente permitir.

Não use PyInstaller `onefile` para o sidecar interno. O único arquivo entregue ao usuário é o instalador NSIS.

## 13. Forma de trabalho

Siga esta ordem:

1. inspecione o repositório e registre o estado inicial;
2. leia as fontes obrigatórias e extraia casos de referência;
3. defina e versione o contrato de dados/IPC;
4. implemente o domínio e seus testes;
5. implemente/refatore o simulador independente da GUI;
6. implemente serial, SQLite e serviços;
7. implemente o processo JSON-RPC;
8. integre Electron Main e preload;
9. integre o React progressivamente;
10. implemente demonstração end-to-end e separe seu banco;
11. valide falhas e recuperação;
12. implemente exportação, backup e funções administrativas;
13. empacote e valide;
14. atualize a documentação.

Faça commits pequenos apenas se o ambiente e a solicitação permitirem. Preserve alterações pré-existentes do usuário. Não use comandos destrutivos, não sobrescreva dados reais e não esconda testes falhando.

Se algo depender do equipamento físico, implemente tudo que puder com evidência existente, marque o teste como `hardware`, forneça o procedimento exato de validação e continue nas partes não bloqueadas.

## 14. Critérios de aceite

O trabalho só está pronto quando:

- o backend Python existe e possui testes automatizados;
- o Electron inicia o backend e realiza handshake;
- o preload oferece API tipada e restrita;
- a UI funciona tanto em hardware quanto em demonstração;
- demonstração usa o backend real e banco separado;
- o frontend não depende de timers de negócio nos modos integrados;
- uma única sessão serial atende toda a aplicação;
- cálculos e unidades possuem nomes inequívocos;
- um ciclo simulado completo gera eventos, atualiza a UI e persiste um registro;
- parar, timeout, falha mecânica e desconexão são tratados sem travar a aplicação;
- autoteste e manutenção usam o backend;
- Resultados consulta o SQLite real;
- CRUD, exportação e backup funcionam;
- o simulador executa os cenários e falhas obrigatórios de forma reproduzível;
- parser passa nos testes de fragmentação e concatenação;
- dados de demonstração e produção não se misturam;
- lint, typecheck, testes Python e testes TypeScript passam;
- a aplicação e o backend encerram sem processos órfãos;
- a build empacotada localiza o sidecar;
- a documentação explica desenvolvimento, demonstração, simulador, hardware, testes e build.

## 15. Entrega

Ao final, apresente:

1. resumo objetivo do que foi implementado;
2. arquitetura final e principais decisões;
3. arquivos principais criados/alterados;
4. comandos exatos para desenvolvimento;
5. comandos exatos para executar o modo demonstração;
6. comandos exatos para iniciar o simulador GUI e headless;
7. comandos exatos para testes e build;
8. resultados dos testes executados;
9. limitações restantes;
10. itens que ainda exigem validação com o equipamento físico;
11. procedimento de rollback/migração e localização dos backups.

Não declare sucesso sem executar as verificações disponíveis e informar os resultados reais.
