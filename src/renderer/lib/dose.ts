import type {
  ChannelCounts,
  DoseCalculationSnapshot,
  DoseValues,
  ReadingStatus,
} from '@/types/ui'

export const DEFAULT_BASELINE_COUNTS = 2000
export const ERASE_THRESHOLD_FACTOR = 1.2

export function calculateDoseMsv(
  counts: number,
  baselineCounts: number,
  ecc: number,
  readerRcf: number,
): number {
  return Math.max(0, (counts - baselineCounts) * ecc * readerRcf)
}

export function calculateDoseValues(
  counts: ChannelCounts,
  snapshot: DoseCalculationSnapshot,
): DoseValues {
  return {
    hp10Msv: calculateDoseMsv(
      counts.hp10Counts,
      snapshot.baselineHp10Counts,
      snapshot.eccHp10,
      snapshot.readerRcf,
    ),
    hp007Msv: calculateDoseMsv(
      counts.hp007Counts,
      snapshot.baselineHp007Counts,
      snapshot.eccHp007,
      snapshot.readerRcf,
    ),
  }
}

export function calculateCountsFromDoseMsv(
  doseMsv: number,
  baselineCounts: number,
  ecc: number,
  readerRcf: number,
): number {
  if (doseMsv <= 0) return baselineCounts
  return Math.round(doseMsv / (ecc * readerRcf) + baselineCounts)
}

export function determineReadingStatus(
  counts: ChannelCounts,
  baselineHp10Counts: number,
  baselineHp007Counts: number,
): ReadingStatus {
  const hp10Threshold = baselineHp10Counts * ERASE_THRESHOLD_FACTOR
  const hp007Threshold = baselineHp007Counts * ERASE_THRESHOLD_FACTOR
  return counts.hp10Counts > hp10Threshold || counts.hp007Counts > hp007Threshold
    ? 'Need to Erase'
    : 'Ready to Use'
}
