import { t } from '@/content/i18n'
import { formatCounts, formatDate, formatDateTime, formatDose, formatFactor } from '@/lib/format'
import type { BackgroundRecord, DoseRecord, Dosimeter, Reader, ReadingStatus } from '@/types/ui'

export interface ExportPayload {
  headers: string[]
  rows: Array<Record<string, unknown>>
}

type ResultsDataset = 'readings' | 'background' | 'dosimeters' | 'readers'
type ResultsRow = DoseRecord | BackgroundRecord | Dosimeter | Reader

function readingStatusLabel(status: ReadingStatus): string {
  return status === 'Ready to Use' ? t.reading.status.ready : t.reading.status.needErase
}

export function buildResultsExportPayload(
  dataset: ResultsDataset,
  rows: readonly ResultsRow[],
): ExportPayload {
  if (dataset === 'readings') {
    const headers = [
      t.results.columns.time,
      t.results.columns.dosimeter,
      t.results.columns.hp10Msv,
      t.results.columns.hp007Msv,
      t.results.columns.hp10Counts,
      t.results.columns.hp007Counts,
      t.results.columns.status,
    ]
    return {
      headers,
      rows: (rows as readonly DoseRecord[]).map((row) => ({
        [headers[0]]: formatDateTime(row.time),
        [headers[1]]: row.dosimeterId,
        [headers[2]]: formatDose(row.hp10Msv),
        [headers[3]]: formatDose(row.hp007Msv),
        [headers[4]]: formatCounts(row.hp10Counts),
        [headers[5]]: formatCounts(row.hp007Counts),
        [headers[6]]: readingStatusLabel(row.status),
      })),
    }
  }

  if (dataset === 'background') {
    const headers = [
      t.results.columns.time,
      t.results.columns.dosimeter,
      t.results.columns.hp10Counts,
      t.results.columns.hp007Counts,
      t.results.columns.status,
    ]
    return {
      headers,
      rows: (rows as readonly BackgroundRecord[]).map((row) => ({
        [headers[0]]: formatDateTime(row.time),
        [headers[1]]: row.dosimeterId,
        [headers[2]]: formatCounts(row.hp10Counts),
        [headers[3]]: formatCounts(row.hp007Counts),
        [headers[4]]: readingStatusLabel(row.status),
      })),
    }
  }

  if (dataset === 'dosimeters') {
    const headers = [
      t.results.columns.id,
      t.results.columns.eccHp10,
      t.results.columns.eccHp007,
      t.results.columns.beginDate,
      t.results.columns.endDate,
      t.results.columns.status,
    ]
    return {
      headers,
      rows: (rows as readonly Dosimeter[]).map((row) => ({
        [headers[0]]: row.id,
        [headers[1]]: formatFactor(row.eccHp10),
        [headers[2]]: formatFactor(row.eccHp007),
        [headers[3]]: formatDate(row.beginDate),
        [headers[4]]: formatDate(row.endDate),
        [headers[5]]: row.active ? t.results.activeOne : t.results.inactiveOne,
      })),
    }
  }

  const headers = [
    t.results.columns.id,
    t.results.columns.rcf,
    t.results.columns.active,
    t.results.columns.beginDate,
    t.results.columns.endDate,
  ]
  return {
    headers,
    rows: (rows as readonly Reader[]).map((row) => ({
      [headers[0]]: row.id,
      [headers[1]]: row.rcf.toExponential(3).replace('.', ','),
      [headers[2]]: row.active ? t.results.form.yes : t.results.form.no,
      [headers[3]]: formatDate(row.beginDate),
      [headers[4]]: formatDate(row.endDate),
    })),
  }
}

export function buildRecentReportExport(rows: readonly DoseRecord[]): ExportPayload {
  const headers = [
    t.reading.table.time,
    t.reading.table.dosimeter,
    t.reading.table.hp10,
    t.reading.table.hp007,
    t.reading.table.status,
  ]
  return {
    headers,
    rows: rows.map((row) => ({
      [headers[0]]: formatDateTime(row.time),
      [headers[1]]: row.dosimeterId,
      [headers[2]]: formatDose(row.hp10Msv),
      [headers[3]]: formatDose(row.hp007Msv),
      [headers[4]]: readingStatusLabel(row.status),
    })),
  }
}
