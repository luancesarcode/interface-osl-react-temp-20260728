/* Tipos compartilhados pela interface e pelo futuro contrato do backend.
   Unidades físicas e contagens brutas devem permanecer explícitas. */

export type Theme = 'light' | 'dark'
export type Language = 'pt-BR' | 'en-US' | 'es-ES'

export type ConnectionStatus = 'disconnected' | 'connecting' | 'connected'

export type ReadingMode = 'automatic' | 'calibration' | 'erase'

export type ReadingStage =
  | 'idle'
  | 'feeding'
  | 'barcode'
  | 'reading-hp10'
  | 'reading-hp007'
  | 'erasing'
  | 'rereading'
  | 'ejecting'
  | 'completed-ready'
  | 'completed-erase'
  | 'stopping'
  | 'mechanical-error'
  | 'timeout'

/** Valor técnico gravado no legado; a interface apresenta o texto em pt-BR. */
export type ReadingStatus = 'Ready to Use' | 'Need to Erase'

export interface ChannelCounts {
  hp10Counts: number // inteiro não negativo
  hp007Counts: number // inteiro não negativo
}

export interface DoseValues {
  hp10Msv: number
  hp007Msv: number
}

/** Parâmetros usados no cálculo, preservados para rastreabilidade da leitura. */
export interface DoseCalculationSnapshot {
  baselineHp10Counts: number
  baselineHp007Counts: number
  eccHp10: number
  eccHp007: number
  readerRcf: number
}

export interface DoseRecord extends ChannelCounts, DoseValues, DoseCalculationSnapshot {
  id: string
  time: string // ISO 8601
  dosimeterId: string
  readerId: string
  status: ReadingStatus
}

/** Registro de background: contém contagens, não valores de dose em mSv. */
export interface BackgroundRecord extends ChannelCounts {
  id: string
  time: string // ISO 8601
  dosimeterId: string
  readerId: string
  status: 'Ready to Use'
}

export interface Dosimeter {
  id: string // código de barras (10 dígitos)
  eccHp10: number
  eccHp007: number
  beginDate: string // AAAA-MM-DD
  endDate: string
  active: boolean
}

export interface Reader {
  id: string // ex.: 3001A01
  rcf: number
  active: boolean
  beginDate: string
  endDate: string
}

export type DiagnosticStatus = 'pending' | 'running' | 'ok' | 'warning' | 'fail'

export interface DiagnosticResult {
  key: string
  name: string
  value: number | null
  unit: string
  reference: string
  status: DiagnosticStatus
  note?: string
}

export type ConsoleLineType = 'rx' | 'tx' | 'warn' | 'error'

export interface ConsoleLine {
  id: string
  time: string // HH:MM:SS
  type: ConsoleLineType
  raw: string
  meaning?: string
}

export interface ProtocolCommand {
  command: string
  description: string
}

export type AutotestOutcome = 'success' | 'warning' | 'failure'

export type ResultsVariant = 'filled' | 'empty'

export type ProtectedArea = 'settings' | 'maintenance'

export type ScenarioId =
  | 'operacao-normal'
  | 'desconectado'
  | 'conectando'
  | 'pronto'
  | 'lendo-codigo'
  | 'lendo-hp10'
  | 'lendo-hp007'
  | 'zerando'
  | 'concluido-pronto'
  | 'concluido-zerar'
  | 'parada'
  | 'falha-mecanica'
  | 'timeout'
  | 'resultados-preenchidos'
  | 'resultados-vazios'
  | 'autoteste-aprovado'
  | 'autoteste-atencao'
  | 'autoteste-falha'

export interface ScenarioDefinition {
  id: ScenarioId
  label: string
  group: 'Leitura' | 'Resultados' | 'Autoteste'
}

export interface ToastItem {
  id: number
  title: string
  description?: string
  tone: 'success' | 'info' | 'warning' | 'danger'
}
