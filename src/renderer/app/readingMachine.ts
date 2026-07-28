import type { ReadingMode, ReadingStage } from '@/types/ui'

/*
 * Máquina de estados exclusivamente visual do ciclo de leitura.
 * Agrupa os ~19 códigos de estado do legado em 6 etapas compreensíveis,
 * preservando as mensagens específicas de cada fase.
 */

export interface StageMeta {
  /** Índice da etapa no stepper (0–5). */
  step: number
  /** Estágios transitórios avançam automaticamente na simulação. */
  transient: boolean
  /** Duração da simulação em ms. */
  duration: number
}

export const stageMeta: Record<ReadingStage, StageMeta> = {
  idle: { step: 0, transient: false, duration: 0 },
  feeding: { step: 1, transient: true, duration: 1800 },
  barcode: { step: 2, transient: true, duration: 2400 },
  'reading-hp10': { step: 3, transient: true, duration: 3000 },
  'reading-hp007': { step: 3, transient: true, duration: 3000 },
  erasing: { step: 4, transient: true, duration: 3600 },
  rereading: { step: 4, transient: true, duration: 2600 },
  ejecting: { step: 5, transient: true, duration: 1800 },
  'completed-ready': { step: 5, transient: false, duration: 0 },
  'completed-erase': { step: 5, transient: false, duration: 0 },
  stopping: { step: 5, transient: true, duration: 2200 },
  'mechanical-error': { step: 1, transient: false, duration: 0 },
  timeout: { step: 3, transient: false, duration: 0 },
}

export const ERROR_STAGES: ReadingStage[] = ['mechanical-error', 'timeout']
export const COMPLETED_STAGES: ReadingStage[] = ['completed-ready', 'completed-erase']
export const MEASURING_STAGES: ReadingStage[] = ['reading-hp10', 'reading-hp007']
export const RUNNING_STAGES: ReadingStage[] = [
  'feeding',
  'barcode',
  'reading-hp10',
  'reading-hp007',
  'erasing',
  'rereading',
  'ejecting',
]

export type CyclePlan = 'ready' | 'erase' | 'mechanical' | 'timeout'

export function nextStage(
  current: ReadingStage,
  plan: CyclePlan,
  mode: ReadingMode,
): ReadingStage | null {
  switch (current) {
    case 'feeding':
      if (plan === 'mechanical') return 'mechanical-error'
      return 'barcode'
    case 'barcode':
      return mode === 'erase' ? 'erasing' : 'reading-hp10'
    case 'reading-hp10':
      if (plan === 'timeout') return 'timeout'
      return 'reading-hp007'
    case 'reading-hp007':
      return plan === 'erase' ? 'erasing' : 'ejecting'
    case 'erasing':
      return 'rereading'
    case 'rereading':
      return 'ejecting'
    case 'ejecting':
      if (mode === 'erase') return 'completed-ready'
      return plan === 'erase' ? 'completed-erase' : 'completed-ready'
    case 'stopping':
      return 'idle'
    default:
      return null
  }
}

/** Alvos de dose em mSv determinísticos a partir do código de barras (simulação). */
export function doseTargets(barcode: string, plan: CyclePlan) {
  const hash = barcode.split('').reduce((acc, ch) => acc + ch.charCodeAt(0), 0)
  if (plan === 'erase') {
    const hp10Msv = 2.2 + (hash % 400) / 100
    return { hp10Msv: round3(hp10Msv), hp007Msv: round3(hp10Msv * 1.15) }
  }
  const hp10Msv = 0.001 + (hash % 6) / 1000
  return { hp10Msv: round3(hp10Msv), hp007Msv: round3(hp10Msv * 1.15) }
}

export function easeOutCubic(x: number): number {
  return 1 - Math.pow(1 - x, 3)
}

export function round3(value: number): number {
  return Math.round(value * 1000) / 1000
}
