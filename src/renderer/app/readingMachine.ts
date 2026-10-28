import type { ReadingStage } from '@/types/ui'

/*
 * Agrupa os ~19 códigos de estado do legado em 6 etapas compreensíveis
 * para o indicador de progresso da tela de leitura.
 */

/** Índice da etapa no indicador de progresso (0–5). */
export const stageStep: Record<ReadingStage, number> = {
  idle: 0,
  feeding: 1,
  barcode: 2,
  'reading-hp10': 3,
  'reading-hp007': 3,
  erasing: 4,
  rereading: 4,
  ejecting: 5,
  'completed-ready': 5,
  'completed-erase': 5,
  stopping: 5,
  'mechanical-error': 1,
  timeout: 3,
}

export const ERROR_STAGES: ReadingStage[] = ['mechanical-error', 'timeout']
export const COMPLETED_STAGES: ReadingStage[] = ['completed-ready', 'completed-erase']
export const RUNNING_STAGES: ReadingStage[] = [
  'feeding',
  'barcode',
  'reading-hp10',
  'reading-hp007',
  'erasing',
  'rereading',
  'ejecting',
]
