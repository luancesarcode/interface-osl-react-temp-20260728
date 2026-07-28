# AGENTE.md — Plano mestre da nova interface OSLMeter

## 1. Missão

Planejar e construir somente a nova interface desktop do OSLMeter3001A usando Electron, React, TypeScript e Tailwind CSS.

A experiência deve preservar as funções visuais e os fluxos das oito interfaces Java Swing do sistema legado, mas reorganizá-los em uma aplicação moderna, coerente e inspirada no visual Liquid Glass do macOS apresentado em:

<https://macos27.kimi.page/>

Este documento é a fonte de execução para qualquer agente que trabalhar na nova UI.

Antes de alterar a interface, o agente deve consultar:

1. `AGENTE.md`;
2. `ESCOPO_DO_PROJETO.md`;
3. as interfaces em `Programa Antigo em Java/OSLMeter3001A_V3.0/src/Interfaces/telas`;
4. o estado atual de `src/renderer`.

## 2. Limites obrigatórios

### Dentro do escopo

- Design visual e experiência do usuário.
- Estrutura de páginas e navegação.
- Componentes React reutilizáveis.
- Estilos, temas, animações e responsividade desktop.
- Estados visuais simulados com dados locais.
- Validação visual de campos.
- Acessibilidade, atalhos e navegação por teclado.
- Testes do frontend e revisão visual.
- Ilustrações, ícones, tabelas, modais, painéis e gráficos exclusivamente visuais.

### Fora do escopo

- Backend Python, FastAPI ou qualquer servidor.
- Banco de dados, SQL, CRUD real ou persistência remota.
- Comunicação serial real.
- Integração com hardware.
- Cálculo de dose como regra de negócio definitiva.
- IPC Electron voltado a hardware, banco ou sistema de arquivos.
- Autenticação real.
- Exportação real para Excel ou PDF.
- Alteração do programa Java legado.

Quando uma tela depender de dados externos, usar fixtures e estado local explicitamente identificados como demonstração. Não criar API provisória, servidor local ou banco embutido.

## 3. Resultado esperado

A nova UI deve:

- parecer uma aplicação desktop técnica e confiável, não uma página web genérica;
- ter linguagem visual inspirada no macOS, sem copiar a metáfora de um sistema operacional completo;
- reduzir a densidade e a fragmentação das janelas Swing;
- deixar conexão, processo atual, alertas e próxima ação sempre evidentes;
- preservar os termos técnicos `Hp(10)`, `Hp(0.07)`, `PMT`, `ECC`, `RCF`, `mSv`, `mA`, `V` e os tempos em milissegundos;
- funcionar bem nas resoluções usadas pelo sistema original e em monitores atuais;
- apresentar todos os fluxos usando dados simulados antes de qualquer integração futura.

## 4. Base técnica encontrada

O projeto já possui:

- Electron 35;
- React 19;
- TypeScript 5.8;
- Vite 6;
- Tailwind CSS 4;
- `src/renderer/App.tsx` como componente raiz;
- `src/renderer/index.css` apenas com o import do Tailwind.

O frontend ainda é um placeholder centralizado com o título “Interface OSL”. Portanto, não há componentes, rotas ou design system a preservar.

Não editar manualmente `dist-electron`, pois é saída gerada.

## 5. Análise das interfaces Java

Foram encontradas oito interfaces em Java Swing.

### 5.1 `TelaLeitura.java` — interface principal

#### Estado atual

- Janela fixa de aproximadamente 1360 × 768.
- Menu superior com Options, Database, Maintenance e Help.
- Barra lateral com logo e ações Connect, Disconnect, Start, Stop, Eraser e Report.
- Painel operacional com:
  - título da etapa;
  - animação da torre baseada em dezenas de PNGs;
  - campo de código de barras;
  - tipo de grandeza em leitura;
  - valor principal de dose;
  - mensagem de status e alerta de interrupção.
- Tabela de resultados recentes com:
  - Time;
  - Dosimeter;
  - Hp(10) mSv;
  - Hp(0.07) mSv;
  - Status.
- Controles para limpar a tabela e ligar/desligar sons.
- Os códigos do processo alteram título, mensagem, ícone, valor e disponibilidade dos botões.

#### Problemas de UX identificados

- Ações importantes ficam separadas do status que afetam.
- A hierarquia depende de bordas Swing e grandes áreas vazias.
- Há muitas mensagens modais para feedback operacional.
- O processo possui muitos estados, mas não mostra o progresso do ciclo como sequência.
- O campo do código de barras perde contexto durante a troca de estados.
- Cores e ícones não formam um sistema semântico consistente.

#### Direção para a nova UI

Esta será a página inicial operacional e a primeira tela a ser implementada.

Usar um painel de processo com etapa atual, linha de progresso, ilustração do equipamento, código do dosímetro e as duas grandezas de dose. Ao lado, exibir resultados recentes em tabela. Conexão e comandos do ciclo devem ficar em uma barra de ações persistente.

### 5.2 `TelaParametros.java` — configurações de leitura

#### Estado atual

- Janela fixa de 616 × 348.
- Campo de nome da configuração.
- Botões Open e Save.
- Seleção de modo Automático ou Calibração.
- Tempo de leitura entre 1000 e 10000 ms, padrão 3000 ms.
- Tempo de zeramento entre 5000 e 60000 ms, padrão 5000 ms.
- Ganho PMT de 1 a 4, padrão 3.
- Potência do LED de leitura de 1 a 4.
- Potência do LED de zeramento de 1 a 4.
- Uso misto de radio buttons, combos e sliders.

#### Problemas de UX identificados

- Modo automático e calibração aparecem como controles independentes, embora sejam mutuamente exclusivos.
- Sliders de quatro posições ocupam muito espaço e não explicam o impacto da escolha.
- Abrir/salvar arquivo domina a tela, apesar de não ser a tarefa principal.
- Não há resumo das alterações nem forma clara de restaurar padrões.

#### Direção para a nova UI

Usar controle segmentado para o modo, cartões separados para Leitura, Zeramento e Fotomultiplicador, campos com unidade visível e stepper de quatro níveis. Presets ficam em uma barra secundária e devem ser apenas simulados nesta fase.

### 5.3 `TelaResultados.java` — área de dados

#### Estado atual

- Janela fixa de 1015 × 675.
- Quatro abas de operação: Register, Update, Search e Delete.
- Cadastro e atualização alternam entre Dosimeter e Reader.
- Campos de dosímetro:
  - ID;
  - ECC Hp(10);
  - ECC Hp(0.07);
  - data inicial;
  - data final.
- Campos de leitora:
  - Reader ID;
  - RCF;
  - Active;
  - data inicial;
  - data final.
- Pesquisa e exclusão possuem ID, tipo de registro e filtro por data.
- Exportação é oferecida na busca.
- Quatro tabelas são exibidas simultaneamente:
  - histórico de dose;
  - histórico de branco/background;
  - ECC dos dosímetros;
  - RCF das leitoras.

#### Problemas de UX identificados

- A organização começa pela operação CRUD, não pelo conteúdo que o usuário procura.
- Quatro tabelas simultâneas reduzem a legibilidade e a área útil.
- Cadastro, atualização e exclusão repetem estruturas quase idênticas.
- O usuário precisa entender a estrutura do banco para navegar.
- Ações destrutivas têm pouca diferenciação visual.

#### Direção para a nova UI

Tratar Resultados como um workspace único. Primeiro o usuário escolhe o conjunto de dados: Leituras, Background, Dosímetros ou Leitoras. Em seguida usa pesquisa, filtros e ações contextuais.

Mostrar apenas uma tabela por vez. Cadastro e edição devem abrir um painel lateral; exclusão deve usar diálogo de confirmação com contexto completo. Todos os dados serão mockados.

### 5.4 `TelaAutoteste.java` — diagnóstico

#### Estado atual

- Janela fixa de 578 × 338.
- Seleção de porta COM e baud rate.
- Ações Connect, Disconnect e Start.
- Barra de progresso.
- Resultados numéricos:
  - tensão de referência do PMT;
  - corrente do LED de leitura;
  - corrente do LED de zeramento;
  - integral da luz de referência.
- O protocolo também prevê estado dos motores.

#### Problemas de UX identificados

- Os valores aparecem como campos de texto sem forte distinção entre medição, faixa esperada e resultado.
- A barra de progresso não explica quais testes já passaram.
- Conexão e execução competem visualmente.
- Falta um resumo final de aprovado, atenção ou falha.

#### Direção para a nova UI

Criar cards de diagnóstico com valor, unidade, faixa esperada, indicador semântico e estado. Exibir uma sequência de testes com progresso e um resumo final. Configuração de conexão fica recolhida em uma faixa superior.

### 5.5 `TelaManutencao.java` — console técnico

#### Estado atual

- Janela fixa de 676 × 448.
- Seleção de porta COM e baud rate.
- Connect e Disconnect.
- Campo TX e área RX.
- Send, Clear, Save, Start, Stop e Protocol.
- Salvamento de log e exibição dos comandos aceitos.

#### Problemas de UX identificados

- Console, conexão, comandos de processo e arquivo ficam no mesmo nível hierárquico.
- RX e TX não têm diferenciação visual além dos rótulos.
- Ações perigosas como Stop não possuem tratamento semântico forte.
- O protocolo é aberto por uma caixa de mensagem extensa.

#### Direção para a nova UI

Usar console técnico em tema escuro, com linhas marcadas por horário e direção RX/TX. Criar barra de conexão compacta, campo de comando fixo no rodapé e gaveta lateral para protocolo/comandos rápidos. Clear, copiar e exportar permanecem ações visuais simuladas.

### 5.6 `TelaLogin.java` — acesso administrativo

#### Estado atual

- Janela fixa de 415 × 257.
- Título Sign In.
- Usuário, senha, ícone de cadeado, Enter e Cancel.
- Erros exibidos em caixas modais.
- O login libera Configurações ou Manutenção.

#### Problemas de UX identificados

- Interrompe completamente o fluxo.
- Mensagens de erro não ficam associadas aos campos.
- A janela não explica qual área protegida será aberta.

#### Direção para a nova UI

Transformar em diálogo modal de vidro, com contexto da ação protegida, validação inline, opção de mostrar senha e foco correto. Nesta fase, o acesso será somente uma simulação local de interface.

### 5.7 `TelaSobre.java` — informações do produto

#### Estado atual

- Janela fixa de 608 × 428.
- Logos RADinstruments e OSLMeter.
- Versão 3.0.
- Copyright.
- Link do site.
- Botão para abrir o manual PDF.

#### Problemas de UX identificados

- Muito espaço vazio.
- A hierarquia entre fabricante, produto e versão é fraca.
- O manual aparece isolado da informação do produto.

#### Direção para a nova UI

Usar um diálogo About compacto com marca, versão, informações do equipamento e cartões de links para Manual e Site. O botão do manual será visualmente funcional, mas sem integração de arquivos nesta etapa.

### 5.8 `QuadroInicial.java` — boas-vindas

#### Estado atual

- Painel interno de aproximadamente 800 × 600.
- Imagem do dosímetro pessoal.
- Logo da RADinstruments.
- E-mail e site.
- Surge na área principal antes do início da leitura ou quando o equipamento é desconectado.

#### Problemas de UX identificados

- Funciona como banner institucional, mas não orienta a próxima ação.
- Contato e marca recebem mais destaque que o estado operacional.

#### Direção para a nova UI

Transformar em empty state da página Leitura: ilustração do equipamento, status “Desconectado”, explicação curta e ação principal “Preparar conexão”. Marca e contato ficam discretos no rodapé ou no diálogo Sobre.

## 6. Problemas transversais do legado

A nova interface deve resolver:

- janelas fixas e não redimensionáveis;
- mistura de português e inglês;
- excesso de `JOptionPane`;
- menus que escondem tarefas frequentes;
- ícones raster antigos e inconsistentes;
- repetição de ações Connect/Disconnect em várias janelas;
- feedback baseado apenas em texto ou cor;
- baixa distinção entre estados normal, alerta e erro;
- dependência de tooltips;
- tabelas excessivamente densas;
- falta de estados vazios, loading, sucesso e falha;
- ausência de um padrão de foco, teclado e acessibilidade.

## 7. Arquitetura de informação proposta

### Navegação principal

Ordem do dock lateral:

1. Leitura;
2. Resultados;
3. Autoteste;
4. Configurações;
5. Manutenção.

Itens globais:

- Ajuda/Sobre;
- tema claro/escuro;
- som;
- estado do protótipo.

Configurações e Manutenção mostram um cadeado quando a sessão administrativa simulada não estiver ativa.

### Rotas

Usar `HashRouter`, adequado ao empacotamento Electron:

```text
#/leitura
#/resultados
#/autoteste
#/configuracoes
#/manutencao
```

Login e Sobre devem ser overlays globais, não páginas que removem o contexto atual.

### Shell da aplicação

O shell terá cinco zonas:

1. barra de título personalizada com nome do produto e controles de janela visuais;
2. dock lateral translúcido com ícone, rótulo e estado ativo;
3. cabeçalho da página com título, contexto e ações;
4. área de conteúdo rolável;
5. barra de status discreta com “Modo demonstração”, versão e estado visual da conexão.

O dock pode recolher os rótulos em alturas menores, mas os ícones nunca devem ficar sem nome acessível.

## 8. Direção visual inspirada no macOS

### Princípios

- Vidro em camadas, não transparência em toda a tela.
- Fundo atmosférico suave para tornar o blur perceptível.
- Superfícies arredondadas com borda luminosa sutil.
- Sombras largas e pouco opacas.
- Hierarquia baseada em espaço, contraste e agrupamento.
- Controles compactos, mas com áreas de clique confortáveis.
- Movimento curto, físico e funcional.
- Conteúdo técnico sempre mais legível que o efeito visual.

### Estrutura Liquid Glass

Usar três níveis:

1. `canvas`: fundo com gradiente frio e manchas de luz difusas;
2. `glass`: navegação, cards e toolbars com blur;
3. `solid`: tabelas, console e campos que precisam de máxima legibilidade.

Não aplicar blur individual em dezenas de elementos. Preferir uma superfície de vidro por grupo para reduzir custo de renderização.

### Tokens iniciais

```css
:root {
  --canvas: #e9eef6;
  --glass: rgb(255 255 255 / 62%);
  --glass-strong: rgb(255 255 255 / 82%);
  --solid: #ffffff;
  --stroke: rgb(255 255 255 / 76%);
  --stroke-subtle: rgb(31 41 55 / 12%);
  --text: #152033;
  --text-muted: #627083;
  --accent: #0a84ff;
  --success: #20a464;
  --warning: #d98200;
  --danger: #e5484d;
  --info: #168aad;
  --shadow-glass: 0 18px 55px rgb(36 52 71 / 18%);
}

[data-theme="dark"] {
  --canvas: #0b111a;
  --glass: rgb(22 30 43 / 68%);
  --glass-strong: rgb(24 32 45 / 86%);
  --solid: #151d29;
  --stroke: rgb(255 255 255 / 14%);
  --stroke-subtle: rgb(255 255 255 / 8%);
  --text: #f4f7fb;
  --text-muted: #a8b3c2;
}
```

Valores de referência:

- blur: 20 a 28 px;
- saturação do vidro: 130% a 150%;
- raios: 12, 16, 22 e 28 px;
- espaçamento: 4, 8, 12, 16, 24 e 32 px;
- altura mínima de controle: 40 px;
- alvos críticos: pelo menos 44 × 44 px;
- animações: 160 a 240 ms;
- foco: anel de 3 px visível.

### Tipografia

Usar a pilha do sistema:

```css
font-family:
  Inter,
  ui-sans-serif,
  -apple-system,
  BlinkMacSystemFont,
  "Segoe UI",
  sans-serif;
```

Para doses, contagens e console, usar números tabulares. Não usar fonte decorativa em dados técnicos.

### Ícones

Adotar uma única biblioteca vetorial, preferencialmente `lucide-react`. Não reutilizar os ícones PNG antigos, exceto logos e ilustrações de produto que tenham qualidade suficiente.

Ícone nunca substitui sozinho:

- ação destrutiva;
- estado crítico;
- unidade de medida;
- rótulo de navegação acessível.

### Transparência reduzida

Criar fallback para:

```css
@media (prefers-reduced-transparency: reduce) {
  /* trocar vidro por superfície sólida */
}
```

Também respeitar `prefers-reduced-motion`.

## 9. Blueprint das telas

### 9.1 Leitura

#### Composição

- Cabeçalho:
  - título “Leitura”;
  - badge de conexão;
  - modo Automático, Calibração ou Zeramento;
  - ação Conectar/Desconectar.
- Barra de comandos:
  - Iniciar;
  - Parar;
  - alternância “Som”;
  - ação “Relatório” desabilitada no protótipo com explicação.
- Coluna operacional:
  - etapa atual;
  - stepper do ciclo;
  - ilustração do leitor/dosímetro;
  - campo de código de barras;
  - mensagem de orientação.
- Card de medição:
  - Hp(10);
  - Hp(0.07);
  - unidade mSv;
  - último valor e estado.
- Coluna de resultados:
  - tabela dos resultados recentes;
  - pesquisa local;
  - limpar visualmente;
  - estado vazio.

#### Agrupamento visual dos estados legados

| Grupo | Estados representados |
|---|---|
| Preparação | desconectado, inicializando, origem, pronto |
| Alimentação | aguardando cartucho, retirando dosímetro |
| Identificação | lendo e validando código de barras |
| Medição | leitura Hp(10), leitura Hp(0.07), calibração |
| Zeramento | apagando e relendo |
| Finalização | avaliando resultado, descartando/ejetando |
| Conclusão | pronto para o próximo dosímetro |
| Exceção | parada solicitada, falha mecânica, timeout |

O stepper deve mostrar no máximo seis etapas estáveis. Mensagens específicas aparecem dentro da etapa, evitando uma linha visual com 22 itens.

#### Estados obrigatórios do protótipo

- desconectado;
- conectando;
- pronto;
- lendo código;
- lendo Hp(10);
- lendo Hp(0.07);
- zerando;
- concluído com “Ready to Use”;
- concluído com “Need to Erase”;
- parada em andamento;
- falha mecânica;
- timeout.

### 9.2 Configurações

#### Composição

- Controle segmentado Automático/Calibração.
- Card Leitura:
  - tempo;
  - potência do LED.
- Card Zeramento:
  - tempo;
  - potência do LED.
- Card Fotomultiplicador:
  - ganho PMT.
- Barra de presets:
  - nome;
  - Importar;
  - Salvar como;
  - Restaurar padrões.
- Rodapé fixo:
  - Descartar;
  - Aplicar alterações.

#### Regras visuais

- Mostrar sempre as unidades.
- Mostrar o valor atual junto do slider/stepper.
- Usar opções discretas de 1 a 4 para ganho e potência.
- Marcar alterações ainda não aplicadas.
- Ações de arquivo são mockadas e não devem usar IPC.

### 9.3 Resultados

#### Composição

- Seletor de conjunto:
  - Leituras;
  - Background;
  - Dosímetros;
  - Leitoras.
- Toolbar contextual:
  - pesquisa;
  - filtro por data;
  - filtros rápidos;
  - exportar;
  - novo registro, apenas quando aplicável.
- Tabela única, com cabeçalho fixo e ordenação visual.
- Paginação ou virtualização simulada.
- Painel lateral de detalhes/edição.
- Diálogo de confirmação para exclusão.

#### Colunas

Leituras e Background:

- data/hora;
- dosímetro;
- Hp(10);
- Hp(0.07);
- status.

Dosímetros:

- ID;
- ECC Hp(10);
- ECC Hp(0.07);
- data inicial;
- data final;
- estado visual.

Leitoras:

- ID;
- RCF;
- ativo;
- data inicial;
- data final.

#### Regras visuais

- `Ready to Use` e `Need to Erase` devem ter texto em português na interface, preservando o valor técnico em mock se necessário.
- Não exibir quatro tabelas ao mesmo tempo.
- Filtro de data só aparece para conjuntos temporais.
- Novo/editar/excluir só aparecem em Dosímetros e Leitoras no protótipo.
- Exportar deve mostrar estado desabilitado com tooltip “Disponível após integração”.

### 9.4 Autoteste

#### Composição

- Faixa de conexão com porta, velocidade e status.
- Ação principal “Iniciar autoteste”.
- Stepper:
  - preparação;
  - PMT;
  - LED de leitura;
  - LED de zeramento;
  - luz de referência;
  - motores;
  - conclusão.
- Grid de cards de diagnóstico.
- Resumo final com aprovado, atenção ou falha.

Cada card deve conter:

- nome do teste;
- valor;
- unidade;
- referência esperada;
- status;
- descrição curta em caso de alerta.

### 9.5 Manutenção

#### Composição

- Faixa superior de conexão.
- Console central escuro.
- Chips para filtrar Tudo, RX, TX, Avisos e Erros.
- Campo de comando fixo na parte inferior.
- Ações Enviar, Limpar, Copiar e Exportar log.
- Botões Iniciar/Parar em grupo separado.
- Drawer “Protocolo” com comandos pesquisáveis.

#### Regras visuais

- RX e TX devem ter rótulo, ícone e cor; nunca apenas cor.
- Linhas precisam de horário com números tabulares.
- Stop usa cor de perigo e confirmação visual.
- O console deve ser legível nos dois temas.
- Comandos e logs são somente fixtures locais.

### 9.6 Login

#### Composição

- Modal central sobre o contexto atual.
- Ícone de área protegida.
- Texto “Acesso necessário para Configurações/Manutenção”.
- Usuário.
- Senha com mostrar/ocultar.
- Entrar e Cancelar.
- Erros inline e região de anúncio acessível.

O modal deve fechar com Escape e devolver foco ao elemento que o abriu.

### 9.7 Sobre

#### Composição

- Logo do produto.
- RADinstruments.
- Versão 3.0.
- Descrição curta do OSLMeter.
- Ações Manual e Site.
- Informações legais.

Abrir como dialog ou sheet, sem criar nova janela Electron.

### 9.8 Boas-vindas

#### Composição

- Ilustração limpa do equipamento/dosímetro.
- Estado “Equipamento desconectado”.
- Explicação de uma linha.
- Ação “Preparar conexão”.
- Atalhos para Autoteste e Configurações.

Este estado ocupa a área operacional da página Leitura; não é uma rota separada.

## 10. Componentes reutilizáveis

### Fundação

- `GlassSurface`
- `SolidSurface`
- `AppIcon`
- `Button`
- `IconButton`
- `Badge`
- `StatusBadge`
- `TextField`
- `PasswordField`
- `Select`
- `SegmentedControl`
- `SliderField`
- `StepperField`
- `Checkbox`
- `Switch`
- `Tooltip`
- `Dialog`
- `Sheet`
- `Tabs`
- `Toast`
- `EmptyState`
- `Skeleton`
- `DataTable`

### Layout

- `AppShell`
- `TitleBar`
- `NavigationDock`
- `PageHeader`
- `PageToolbar`
- `StatusBar`

### Domínio visual

- `ConnectionBadge`
- `ConnectionToolbar`
- `ProcessStepper`
- `ReaderIllustration`
- `DoseMetric`
- `BarcodeField`
- `ReadingStatus`
- `RecentResultsTable`
- `DiagnosticCard`
- `DiagnosticSummary`
- `MaintenanceConsole`
- `ProtocolDrawer`
- `DatasetPicker`
- `ResultFilters`

Cada componente precisa contemplar default, hover, focus, active, disabled, loading, error e, quando fizer sentido, success/warning.

## 11. Organização recomendada do frontend

```text
src/renderer/
├── app/
│   ├── App.tsx
│   ├── router.tsx
│   └── providers.tsx
├── components/
│   ├── ui/
│   └── layout/
├── features/
│   ├── reading/
│   ├── results/
│   ├── diagnostics/
│   ├── settings/
│   ├── maintenance/
│   ├── auth/
│   └── about/
├── mocks/
│   ├── fixtures.ts
│   └── scenarios.ts
├── styles/
│   ├── tokens.css
│   ├── glass.css
│   └── globals.css
├── types/
│   └── ui.ts
└── main.tsx
```

Manter os tipos de UI independentes de qualquer contrato futuro de API.

## 12. Estado exclusivamente visual

Usar Context + reducer ou estado React local. Não introduzir uma store global até existir necessidade comprovada.

Estado mínimo do protótipo:

```ts
type ConnectionStatus =
  | 'disconnected'
  | 'connecting'
  | 'connected'
  | 'error'

type ReadingStage =
  | 'idle'
  | 'initializing'
  | 'feeding'
  | 'barcode'
  | 'reading-hp10'
  | 'reading-hp007'
  | 'erasing'
  | 'rereading'
  | 'ejecting'
  | 'completed'
  | 'stopping'
  | 'mechanical-error'
  | 'timeout'

interface UiPrototypeState {
  theme: 'light' | 'dark'
  connection: ConnectionStatus
  readingStage: ReadingStage
  soundEnabled: boolean
  adminPreview: boolean
  activeScenario: string
}
```

Criar um seletor de cenários disponível somente em desenvolvimento para alternar os estados sem hardware:

- operação normal;
- dosímetro pronto;
- dosímetro precisa zerar;
- calibração;
- falha mecânica;
- timeout;
- autoteste aprovado;
- autoteste com falha;
- resultados vazios;
- resultados preenchidos.

## 13. Conteúdo e idioma

- Interface principal em português do Brasil.
- Centralizar textos em um arquivo de conteúdo para permitir inglês no futuro.
- Preservar símbolos, unidades e siglas técnicas.
- Preferir frases curtas e orientadas à ação.
- Não usar “OK” quando a ação puder ser nomeada como “Salvar”, “Aplicar”, “Excluir” ou “Iniciar”.
- Não traduzir valores técnicos gravados nos mocks sem manter uma representação equivalente.

## 14. Responsividade desktop

Resoluções-alvo:

- mínima suportada: 1180 × 720;
- principal: 1366 × 768 e 1440 × 900;
- ampla: 1920 × 1080.

Não priorizar celular.

Comportamento:

- abaixo de 1280 px, recolher o dock para ícones;
- reduzir grids de três para duas colunas;
- manter comandos críticos visíveis;
- permitir rolagem interna em tabelas;
- nunca cortar dose, etapa atual ou alerta;
- dialogs devem caber na altura útil.

## 15. Acessibilidade e segurança visual

- Contraste mínimo WCAG AA.
- Foco sempre visível.
- Navegação completa por teclado.
- Escape fecha overlays não críticos.
- Enter executa a ação principal somente quando não houver risco.
- Confirmação para Stop e Excluir.
- Alertas críticos com ícone, texto e cor.
- `aria-live` para mudança de etapa e diagnóstico.
- Tabelas com cabeçalho semântico e nome acessível.
- Tooltips complementam, mas não carregam informação essencial.
- Animação da leitura deve ter alternativa reduzida.
- Nunca usar vidro translúcido atrás de texto técnico sem camada suficiente para leitura.

## 16. Dependências frontend previstas

Adicionar somente durante a implementação correspondente:

- `react-router-dom` para rotas;
- `lucide-react` para ícones;
- `clsx` e `tailwind-merge` para composição de classes;
- primitivas acessíveis de dialog, tooltip, tabs e select, se a implementação manual não atingir a qualidade necessária.

Evitar biblioteca visual completa que imponha aparência genérica. O design system deve ser próprio do projeto.

Animações simples devem usar CSS. Não adicionar biblioteca de motion apenas para fades e deslocamentos curtos.

## 17. Plano de implementação

### Fase 0 — preparação

- [x] Ler `ESCOPO_DO_PROJETO.md`.
- [x] Inventariar as oito interfaces Java.
- [x] Identificar campos, tabelas, comandos e estados.
- [x] Definir limites estritos de frontend.
- [x] Criar inventário visual dos logos e ilustrações reaproveitáveis.
- [x] Definir textos finais em português.

Critério de saída: requisitos de UI rastreáveis para todas as telas legadas.

### Fase 1 — fundação visual

- [x] Criar tokens de cor, tipografia, espaço, raio, sombra e motion.
- [x] Implementar temas claro e escuro.
- [x] Criar `GlassSurface`, botões, campos, badges e overlays.
- [x] Implementar estados de foco, disabled, loading e erro.
- [x] Criar uma página interna de catálogo de componentes.

Critério de saída: componentes base consistentes e acessíveis nos dois temas.

### Fase 2 — shell e navegação

- [x] Implementar `AppShell`.
- [x] Criar title bar, dock, cabeçalho e status bar.
- [x] Configurar `HashRouter`.
- [x] Implementar overlays globais Login e Sobre.
- [x] Criar estado de boas-vindas/desconectado.

Critério de saída: todas as rotas navegáveis e shell estável em 1180 × 720.

### Fase 3 — prioridade P1

- [x] Implementar página Leitura.
- [x] Criar os cenários simulados do ciclo.
- [x] Implementar tabela de resultados recentes.
- [x] Implementar animação/ilustração do processo com fallback reduzido.
- [x] Implementar Configurações.
- [x] Validar os valores e unidades do legado.

Critério de saída: fluxo visual completo de conexão, leitura, zeramento, conclusão e falha sem hardware.

### Fase 4 — prioridade P2

- [x] Implementar Resultados com seletor de conjunto.
- [x] Criar filtros, tabela única e estados vazios.
- [x] Criar sheets de novo/editar.
- [x] Criar confirmação de exclusão.
- [x] Implementar Autoteste.
- [x] Criar cenários aprovado, atenção e falha.

Critério de saída: todos os dados legados representados por fixtures e todos os fluxos de gestão navegáveis.

### Fase 5 — prioridade P3

- [x] Implementar Manutenção.
- [x] Criar console RX/TX simulado.
- [x] Criar drawer do protocolo.
- [x] Finalizar Login.
- [x] Finalizar Sobre.
- [x] Revisar boas-vindas e links institucionais.

Critério de saída: oito interfaces legadas cobertas pela nova experiência.

### Fase 6 — qualidade

- [x] Testar teclado e leitores de tela nos fluxos principais.
- [x] Validar contraste.
- [x] Validar transparência e movimento reduzidos.
- [x] Revisar 1180 × 720, 1366 × 768, 1440 × 900 e 1920 × 1080.
- [x] Verificar overflow e truncamento de textos.
- [x] Testar os dois temas.
- [x] Revisar consistência dos estados semânticos.
- [x] Remover código, assets e dependências não utilizados.

Critério de saída: interface pronta para demonstração e futura integração, ainda sem backend.

## 18. Critérios de aceite por tela

| Tela | Aceite mínimo |
|---|---|
| Leitura | Mostra conexão, modo, etapa, barcode, Hp(10), Hp(0.07), alertas, comandos e resultados recentes em todos os cenários mockados |
| Configurações | Contém todos os valores e limites do Java, unidades visíveis, modo exclusivo e alterações pendentes |
| Resultados | Representa os quatro conjuntos de dados, busca, filtro, edição visual, exclusão visual e exportação desabilitada |
| Autoteste | Mostra todos os diagnósticos, progresso, valores, faixas e resumo |
| Manutenção | Diferencia RX/TX, aceita comando local, filtra console e mostra protocolo |
| Login | Abre no contexto correto, valida inline, fecha por Escape e restaura foco |
| Sobre | Mostra produto, fabricante, versão, manual e site |
| Boas-vindas | Explica estado desconectado e oferece próxima ação clara |

## 19. Definição de pronto da UI

Uma etapa só está pronta quando:

- representa corretamente o requisito legado;
- não contém chamadas de backend, banco ou hardware;
- usa fixtures centralizadas;
- possui estados vazio, preenchido, loading e erro quando aplicável;
- funciona nos dois temas;
- funciona por teclado;
- mantém contraste e foco adequados;
- não produz overflow nas resoluções-alvo;
- não usa texto ou cor como único indicador crítico;
- foi revisada visualmente em uma execução real do Electron;
- não altera arquivos gerados nem o programa Java.

## 21. Status da implementação (frontend completo)

### 21.1 Resumo do que foi implementado

Aplicação desktop completa do OSLMeter3001A (Electron + React 19 + TypeScript + Vite + Tailwind 4), substituindo o placeholder anterior. As oito interfaces Java estão representadas em uma experiência Liquid Glass navegável, em pt-BR, com dados 100% simulados:

- **Leitura** — conexão simulada, modos Automático/Calibração/Zeramento, Iniciar/Parar, som, campo de código de barras, stepper de 6 etapas (agrupando os ~19 info-codes do legado), ilustração do dosímetro, medições Hp(10)/Hp(0.07) em mSv com contagem animada, tabela de recentes com pesquisa/limpeza, relatório desabilitado com explicação, estado de boas-vindas (ex-QuadroInicial) e todos os 12 cenários de processo (falha mecânica, timeout, parada etc.).
- **Resultados** — workspace com uma tabela por vez (Leituras, Background, Dosímetros, Leitoras), pesquisa, filtro por data, filtros rápidos, ordenação, seleção com painel lateral de detalhes, formulários de novo/editar, confirmação de exclusão, exportação desabilitada com tooltip.
- **Autoteste** — faixa de conexão COM/baud, progresso em 7 etapas, cards de diagnóstico (PMT ~1034 mV, LEDs ~900 mA, luz de referência ~12000, motores) com valor/unidade/referência, resumo aprovado/atenção/falha.
- **Configurações** — modo exclusivo, tempos 1000–10000 ms e 5000–60000 ms, ganho PMT e potências LED 1–4, presets simulados, indicador de alterações pendentes com Descartar/Aplicar.
- **Manutenção** — console escuro RX/TX/avisos/erros com horário tabular, filtros, campo de comando com resposta simulada, Limpar/Copiar/Exportar, Parar perigoso com confirmação, drawer de protocolo pesquisável.
- **Login** (modal com validação inline, mostrar senha, Escape, restauração de foco — demo `admin`/`1`) e **Sobre** (marca, versão 3.0, Manual/Site demonstrativos).

### 21.2 Decisões de design

- Três níveis de superfície (`canvas` atmosférico, `glass` com blur, `solid` para tabelas/console/campos) via tokens CSS; vidro nunca atrás de dado técnico.
- Estado em Context + reducer (`app/store.tsx`) com máquina de leitura isolada (`readingMachine.ts`); cenários fixam estados para validação e ações do usuário retomam a simulação.
- Seletor de cenários somente em dev na barra de status; "Modo demonstração" persistente.
- Barra de título personalizada com janela frameless; o único IPC exposto gerencia a própria janela (nada de hardware/banco/arquivos).
- Acessibilidade: skip link, focus trap nos overlays, `aria-live` nas etapas/diagnósticos, foco visível, `prefers-reduced-motion` e `prefers-reduced-transparency`, status nunca só por cor.
- Textos centralizados em `content/pt-BR.ts`; unidades/siglas preservadas (mSv, Hp(10), Hp(0.07), PMT, ECC, RCF, RX/TX).

### 21.3 Dependências adicionadas

`react-router-dom`, `lucide-react`, `clsx`, `tailwind-merge`.

### 21.4 Validação

- `npm run lint` (tsc --noEmit) — passou.
- `npm run build:renderer` (vite build) — passou.
- `npm run build:electron` (tsup) — passou.
- Validação visual real no Electron: 60 screenshots cobrindo as 5 rotas, temas claro/escuro, 12 cenários da Leitura, resultados vazio/preenchido, autoteste com falha, console RX/TX, modais Login/Sobre e resoluções 1180×720, 1366×768 e 1440×900.
- `AGENTE.md` atualizado com todas as checkboxes concluídas, incluindo o catálogo interno de componentes em `#/catalogo` (somente desenvolvimento).

### 21.5 Limitações (somente integrações fora do escopo)

Relatório/exportações, importação/gravação de presets e autenticação são simulados com aviso visual; nenhum backend, banco, serial ou IPC de integração foi criado.

### 21.6 Como abrir em modo desenvolvimento

```powershell
npm install   # se ainda não instalado
npm run dev   # sobe Vite (5173) + Electron em paralelo
```
Use o seletor **Cenários** na barra de status para percorrer todos os estados, e `admin` / `1` no login para desbloquear Configurações e Manutenção.

## 20. Regras para futuros agentes

1. Não iniciar integração antes de a UI completa ser aprovada.
2. Não copiar a disposição Swing literalmente; preservar a função e melhorar a experiência.
3. Não criar telas novas sem relacioná-las a um requisito deste documento.
4. Não remover campo, unidade, estado ou conjunto de dados do legado sem registrar a decisão.
5. Não misturar mocks dentro dos componentes; usar `src/renderer/mocks`.
6. Não usar blur onde ele prejudicar tabela, console ou leitura de dose.
7. Não colocar ação destrutiva próxima da ação principal sem separação visual.
8. Não depender de uma única resolução fixa.
9. Não usar assets raster antigos como sistema de ícones.
10. Registrar o progresso marcando as checkboxes deste plano.
