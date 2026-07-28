# Escopo do Projeto — Interface OSL React

## 1. Visão Geral

**Objetivo:** Refatorar o frontend do software **OSLMeter3001A V3.0** (Sistema OSL Automático) para uma stack moderna (Electron + React + Tailwind CSS + TypeScript) e posteriormente reimplementar o backend em Python.

**Sistema original:** Software em Java (Swing) para controle do leitor **LumiDeteck3001A** — um leitor de dosímetros por Luminescência Opticamente Estimulada (OSL) para dosimetria pessoal radiológica.

---

## 2. Stack Atual (Já Configurada)

| Camada | Tecnologia |
|--------|-----------|
| Desktop | Electron 35 |
| Frontend | React 19 + TypeScript |
| Bundler | Vite 6 |
| Estilização | Tailwind CSS 4 |
| Build Electron | tsup |
| Empacotamento | electron-builder |

### 2.1 Estrutura de Diretórios

```
D:\RAD\Interface_OSL_React\
├── src/
│   ├── main/index.ts          # Processo principal Electron
│   ├── preload/index.ts       # Ponte de segurança (contextBridge)
│   └── renderer/              # Aplicação React
│       ├── index.html
│       ├── main.tsx            # Ponto de entrada React
│       ├── App.tsx             # Componente raiz
│       ├── index.css           # Import do Tailwind
│       └── vite-env.d.ts
├── BD/                         # Assets do banco de dados
├── Programa Antigo em Java/    # Código fonte legado
├── package.json
├── vite.config.ts
├── tsconfig.json
├── electron-builder.yml
└── .gitignore
```

### 2.2 Scripts Disponíveis

- `npm run dev` — Sobe Vite + Electron em paralelo
- `npm run build` — Compila tudo + gera instalador
- `npm run build:electron` — Compila apenas main + preload

---

## 3. Análise do Sistema Legado (Java)

### 3.1 Telas do Java Swing

| Tela | Classe | Função |
|------|--------|--------|
| **Principal** | `TelaLeitura.java` (~3800 linhas) | Janela principal 1360x768. Controle da leitura, display de dose em tempo real, tabela de resultados, comunicação serial, lógica de negócio |
| **Parametros** | `TelaParametros.java` (~787 linhas) | Configuração: modo (Automático/Calibração), ganho PMT (1-4), tempo de leitura (1-10s), tempo de zeramento (5-60s), potência LED (1-4) |
| **Resultados** | `TelaResultados.java` (~3866 linhas) | CRUD completo do banco: 4 abas (Cadastrar, Atualizar, Pesquisar, Excluir) em 4 tabelas. Exportação para Excel |
| **Autoteste** | `TelaAutoteste.java` (~952 linhas) | Diagnóstico de hardware: tensão PMT, corrente LEDs, luz de referência, status motores |
| **Manutenção** | `TelaManutencao.java` (~1067 linhas) | Console serial: monitorar RX/TX, enviar comandos, salvar logs |
| **Login** | `TelaLogin.java` (~249 linhas) | Senhas fixas: "1"=Config, "2"=Manutenção |
| **Sobre** | `TelaSobre.java` (~280 linhas) | Versão, link para manual PDF, site |
| **Inicial** | `QuadroInicial.java` (~144 linhas) | Splash/welcome interno com logo |

---

## 4. Banco de Dados — MySQL

### 4.1 Esquema (BD_osl_reader_auto)

```sql
-- Tabela: leitoras_osl
-- Leitores OSL (equipamentos)
id              INT UNSIGNED AUTO_INCREMENT PRIMARY KEY
reader_id       VARCHAR(20) NOT NULL       -- Ex: '3001A01'
reader_rcf      DOUBLE NOT NULL            -- Fator de Correção do Leitor
reader_active   VARCHAR(5) NOT NULL        -- 'yes' / 'no'
begin_date      DATE
end_date        DATE

-- Tabela: ecc_dosimetros
-- Coeficientes de Correção do Elemento (ECC)
id              INT UNSIGNED AUTO_INCREMENT PRIMARY KEY
dosimeter_id    VARCHAR(10) NOT NULL       -- Código de barras (10 dígitos)
ecc_hp10        DOUBLE NOT NULL            -- ECC para canal Hp(10)
ecc_hp007       DOUBLE NOT NULL            -- ECC para canal Hp(0.07)
begin_date      DATE
end_date        DATE

-- Tabela: historico_dose
-- Histórico de leituras de dose
id              INT UNSIGNED AUTO_INCREMENT PRIMARY KEY
time_dos        TIMESTAMP                  -- Data/hora da leitura
dosimeter_id    VARCHAR(10) NOT NULL
hp10_dos        INT UNSIGNED NOT NULL      -- Contagens brutas Hp(10)
hp007_dos       INT UNSIGNED NOT NULL      -- Contagens brutas Hp(0.07)
status_dos      VARCHAR(30) NOT NULL       -- 'Need to Erase' / 'Ready to Use'

-- Tabela: historico_branco
-- Leituras de background (baseline)
id              INT UNSIGNED AUTO_INCREMENT PRIMARY KEY
time_bg         TIMESTAMP
dosimeter_id    VARCHAR(10) NOT NULL
hp10_bg         INT UNSIGNED NOT NULL
hp007_bg        INT UNSIGNED NOT NULL
status_bg       VARCHAR(30) NOT NULL       -- 'Ready to Use'

-- Tabela: calibracao_1mSv
-- Dados de calibração com dosímetros de 1 mSv
id              INT UNSIGNED AUTO_INCREMENT PRIMARY KEY
time_liquida    TIMESTAMP
dosimeter_id    VARCHAR(10) NOT NULL
hp10_liquida    INT UNSIGNED NOT NULL      -- Área líquida Hp(10)
hp007_liquida   INT UNSIGNED NOT NULL      -- Área líquida Hp(0.07)
```

### 4.2 Conexão (original)

```
URL:  jdbc:mysql://127.0.0.1:3306/bd_osl_reader_auto
User: root
Pass: admin
```

---

## 5. Protocolo de Comunicação Serial

### 5.1 Configuração da Porta

- **Biblioteca:** RXTX (gnu.io)
- **Porta padrão:** COM54
- **Baud rate:** 115200
- **Data bits:** 8
- **Stop bits:** 1
- **Paridade:** Nenhuma
- **Flow control:** Nenhum

### 5.2 Formato do Frame

```
#S1%{comando}{parametros}&
```

- Início: `#S1%`
- Fim: `&`

### 5.3 Comandos (PC → MCU)

| Comando | Função |
|---------|--------|
| `#S1%C0001&` | Iniciar processo |
| `#S1%C0010&` | Parar processo |
| `#S1%C0011&` | Iniciar autoteste |
| `#S1%C0100&` | Descartar dosímetro OK |
| `#S1%C0101&` | Descartar dosímetro NOT OK |
| `#S1%C0110&` | Confirmar código de barras |
| `#S1%C1000&` | Iniciar zeramento |
| `#S1%C1001&` | Habilitar botão Iniciar/Parar |
| `#S1%C1010&` | Desabilitar botão Iniciar/Parar |
| `#S1%M{modo}G{ganho}L{tempoLeitura_ms}P{potLEDLeitura}Z{tempoZeramento_ms}Q{potLEDZeramento}&` | Configurar parâmetros |

### 5.4 Dados Recebidos (MCU → PC)

| Prefixo | Dado |
|---------|------|
| `#L1%R...&` | Número serial do leitor |
| `#L1%I...&` | Código de estado (7 bits) |
| `#L1%A...&` | Dado Hp(10) em tempo real |
| `#L1%B...&` | Dado Hp(0.07) em tempo real |
| `#L1%L...&` | Integral da luz de referência (autoteste) |
| `#L1%E...&` | Corrente do LED de leitura (autoteste) |
| `#L1%F...&` | Corrente do LED de zeramento (autoteste) |
| `#L1%V...&` | Tensão de referência do PMT (autoteste) |
| `#L1%M...&` | Status dos motores (autoteste) |

### 5.5 Máquina de Estados (Info Codes)

| Código | Estado |
|--------|--------|
| 0000000 | Inicializando processo |
| 0000001 | Motores na origem |
| 0000010 | Removendo dosímetro do cartucho |
| 0000011 | Lendo código de barras |
| 0000100 | Verificando código de barras |
| 0000101 | Fim da leitura, avaliar descarte |
| 0000110 | Zerando dosímetro |
| 0000111 | Relendo dosímetro |
| 0001000 | Fim da releitura, mostrar resultados |
| 0001001 | Ejetando dosímetro |
| 0001010 | Dosímetro descartado |
| 0001011 | Aguardando novo cartucho |
| 0001100 | Falha mecânica |
| 0001101 | Interrompido pelo usuário |
| 0001110 | Start recebido do MCU |
| 0001111 | Stop recebido do MCU |
| 0010000 | Leitura Hp10 completa |
| 0010001 | Leitura Hp0.07 completa |
| 0010010 | Timeout de comunicação |

---

## 6. Lógica de Negócio (Cálculo de Dose)

### 6.1 Fórmula da Dose

```
doseHp10(mSv)  = (integralOSL_HP10 * ECC_Hp10  * RCF) - (baseline * ECC_Hp10  * RCF)
doseHp007(mSv) = (integralOSL_HP007 * ECC_Hp007 * RCF) - (baseline * ECC_Hp007 * RCF)
```

Onde:
- `integralOSL_HP10/HP007` = contagens brutas acumuladas pelo PMT durante a leitura
- `ECC_Hp10/ECC_Hp007` = Coeficiente de Correção do Elemento (tabela `ecc_dosimetros`)
- `RCF` = Fator de Correção do Leitor (tabela `leitoras_osl`)
- `baseline` = leitura de background (`historico_branco`, default 2000 contagens)

### 6.2 Determinação de Status

- Se `integral > baseline * 1.2` → **"Need to Erase"** (armazenado em `historico_dose`)
- Se `integral <= baseline * 1.2` → **"Ready to Use"** (armazenado em `historico_branco`)

### 6.3 Fluxo de Calibração

1. Ler dosímetro (pré-dose) → `integralOSL_HP10/HP007`
2. Zerar dosímetro (apagar opticalmente)
3. Reler dosímetro (pós-zeramento) → `integralOSL_HP10_branco_cal/HP007_branco_cal`
4. Área líquida = dose - residual
5. Se área líquida entre 20000 e 150000 contagens → armazenar em `calibracao_1mSv`
6. Calcular `media_geral_cal` = média de todas as últimas HP10 líquidas + HP007 líquidas / 2
7. Novo ECC para cada dosímetro = `media_geral_cal / area_liquida`
8. Novo RCF para o leitor = `1.0 / media_geral_cal`

### 6.4 Parâmetros de Leitura

| Parâmetro | Valores | Default |
|-----------|---------|---------|
| Modo | 1 (Automático) / 2 (Calibração) | 1 |
| Ganho PMT | 1 a 4 | 3 |
| Tempo de Leitura | 1000 a 10000 ms | 3000 |
| Potência LED Leitura | 1 a 4 | 4 |
| Tempo de Zeramento | 5000 a 60000 ms | 5000 |
| Potência LED Zeramento | 1 a 4 | 4 |

---

## 7. Plano de Migração — Frontend

### 7.1 Telas a Implementar

| Prioridade | Tela | Funcionalidades |
|-----------|------|-----------------|
| **P1** | **Leitura (Principal)** | Display dose Hp(10)/Hp(0.07), botões Conectar/Iniciar/Parar, tabela de resultados, animação da torre, código de barras |
| **P1** | **Configuração (Parâmetros)** | Modo, ganho PMT, tempos, potências LED — mesmos campos do Java |
| **P2** | **Resultados (CRUD)** | 4 abas (Cadastrar, Atualizar, Pesquisar, Excluir) sobre as 4 tabelas. Exportar Excel |
| **P2** | **Autoteste** | Diagnóstico visual: PMT, LEDs, motores com indicadores |
| **P3** | **Manutenção** | Console serial para debug, log de RX/TX |
| **P3** | **Login** | Tela simples para acesso a Config/Manutenção |
| **P3** | **Sobre** | Versão, manual, links |
| **P3** | **Splash/Welcome** | Tela inicial com logo |

### 7.2 Estado Global (Context API ou Zustand)

```
AppState {
  // Conexão
  connection: { status, port, baudRate }
  
  // Parâmetros
  config: { mode, pmtGain, readTime, ledPower, eraseTime, eraseLedPower }
  
  // Leitura
  reading: { isRunning, currentDoseHp10, currentDoseHp007, barcode }
  results: DoseResult[]   // { time, dosimeterId, hp10, hp007, status }
  
  // Banco
  readers: Leitora[]
  dosimeters: Dosimetro[]
  history: Historico[]
  background: Background[]
  calibration: Calibracao[]
}
```

### 7.3 Serial (Python Backend Futuro)

Atualmente o Electron não tem comunicação serial configurada. O plano é:

1. **Fase 1:** Frontend React puro (já configurado) + prototipação das telas
2. **Fase 2:** Backend Python com FastAPI para API REST + WebSocket para dados em tempo real
3. **Fase 3:** Comunicação serial via Python (pyserial) entre o backend e o hardware LumiDeteck3001A

```
Electron (interface) ←→ HTTP/WS ←→ Python (FastAPI) ←→ Serial ←→ Hardware
```

---

## 8. Próximos Passos

1. Instalar MySQL e criar o banco `bd_osl_reader_auto` com as 5 tabelas
2. Implementar o sistema de rotas (React Router) para as telas
3. Criar componentes atômicos (botões, inputs, tabelas, modais)
4. Implementar tela de Leitura (principal) com layout similar ao Java
5. Implementar tela de Configuração (parâmetros)
6. Configurar backend Python + WebSocket + comunicação serial
7. Implementar lógica de cálculo de dose no frontend (enquanto backend não fica pronto)
8. Implementar CRUD de Resultados
9. Implementar Autoteste, Manutenção, Login, Sobre
