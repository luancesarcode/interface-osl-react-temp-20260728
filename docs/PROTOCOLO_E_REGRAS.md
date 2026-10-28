# Protocolo serial e regras de cálculo — OSLMeter3001A

Referência técnica do equipamento LumiDeteck3001A, herdada do software Java
original (OSLMeter3001A V3.0). A implementação atual fica em
`backend/src/osl_backend/protocol.py` (frames) e `domain.py` (cálculo de dose).

## 1. Porta serial

| Parâmetro | Valor |
|---|---|
| Baud rate | 115200 |
| Data bits | 8 |
| Stop bits | 1 |
| Paridade | Nenhuma |
| Controle de fluxo | Nenhum |

## 2. Formato do frame

```
#S1%{comando}{parametros}&    PC → equipamento
#L1%{tipo}{valor}&            equipamento → PC
```

## 3. Comandos (PC → equipamento)

| Comando | Função |
|---|---|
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

## 4. Dados recebidos (equipamento → PC)

| Prefixo | Dado |
|---|---|
| `#L1%R...&` | Número serial do leitor |
| `#L1%I...&` | Código de estado (7 bits) |
| `#L1%A...&` | Dado Hp(10) em tempo real |
| `#L1%B...&` | Dado Hp(0.07) em tempo real |
| `#L1%L...&` | Integral da luz de referência (autoteste) |
| `#L1%E...&` | Corrente do LED de leitura (autoteste) |
| `#L1%F...&` | Corrente do LED de zeramento (autoteste) |
| `#L1%V...&` | Tensão de referência do PMT (autoteste) |
| `#L1%M...&` | Status dos motores (autoteste) |

## 5. Códigos de estado

| Código | Estado |
|---|---|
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
| 0001110 | Start recebido do equipamento |
| 0001111 | Stop recebido do equipamento |
| 0010000 | Leitura Hp(10) completa |
| 0010001 | Leitura Hp(0.07) completa |
| 0010010 | Timeout de comunicação |

## 6. Cálculo de dose

```
Hp(10)   [mSv] = (contagens_Hp10  − baseline) × ECC_Hp10  × RCF
Hp(0.07) [mSv] = (contagens_Hp007 − baseline) × ECC_Hp007 × RCF
```

- **Contagens:** integral bruta acumulada pelo PMT durante a leitura.
- **ECC:** coeficiente de correção do elemento, por dosímetro e por canal.
- **RCF:** fator de correção da leitora.
- **Baseline:** leitura de background (padrão: 2000 contagens). Doses negativas são tratadas como zero.

**Status da leitura:** se as contagens de qualquer canal passam de `baseline × 1,2`,
o dosímetro fica **Need to Erase** e é zerado e relido. Caso contrário, fica **Ready to Use**.

### Calibração (procedimento do software original)

1. Ler o dosímetro irradiado com 1 mSv.
2. Zerar e reler; a área líquida é a leitura menos o residual.
3. Aceitar áreas líquidas entre 20 000 e 150 000 contagens.
4. `media_geral` = média das áreas líquidas Hp(10) e Hp(0.07).
5. Novo ECC de cada dosímetro = `media_geral / área_líquida`; novo RCF da leitora = `1 / media_geral`.

## 7. Parâmetros de leitura

| Parâmetro | Valores | Padrão |
|---|---|---|
| Modo | Automático / Calibração | Automático |
| Ganho do PMT | 1 a 4 | 4 |
| Tempo de leitura | 1 000 a 10 000 ms | 3 000 |
| Potência do LED de leitura | 1 a 4 | 4 |
| Tempo de zeramento | 5 000 a 60 000 ms | 5 000 |
| Potência do LED de zeramento | 1 a 4 | 4 |

## 8. Esquema do banco legado (MySQL do software Java)

Mantido como referência para migração de dados antigos. O esquema completo
está em `tools/benchmarks/BD_OSLMeter3001A.sql`; o aplicativo atual usa SQLite
(`backend/src/osl_backend/database.py`).

| Tabela legada | Equivalente atual |
|---|---|
| `leitoras_osl` (reader_id, reader_rcf, reader_active, datas) | `readers` |
| `ecc_dosimetros` (dosimeter_id, ecc_hp10, ecc_hp007, datas) | `dosimeters` |
| `historico_dose` (contagens Hp(10)/Hp(0.07), status) | `readings` |
| `historico_branco` (leituras de background) | `readings` com status Ready to Use |
| `calibracao_1mSv` (áreas líquidas) | — |
