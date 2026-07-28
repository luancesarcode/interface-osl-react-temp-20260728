import type { OslBackendApi } from '../../shared/backend-contract'
import type { BackgroundRecord, DoseRecord, Dosimeter, Reader } from '@/types/ui'

export function getBackendClient(): OslBackendApi | null {
  return window.electronAPI?.backend ?? null
}

export function toDoseRecord(value: Record<string, unknown>): DoseRecord {
  return {
    id: String(value.id),
    time: String(value.time),
    dosimeterId: String(value.dosimeter_id),
    readerId: String(value.reader_id),
    hp10Counts: Number(value.hp10_counts),
    hp007Counts: Number(value.hp007_counts),
    hp10Msv: Number(value.hp10_msv),
    hp007Msv: Number(value.hp007_msv),
    baselineHp10Counts: Number(value.baseline_hp10_counts),
    baselineHp007Counts: Number(value.baseline_hp007_counts),
    eccHp10: Number(value.ecc_hp10),
    eccHp007: Number(value.ecc_hp007),
    readerRcf: Number(value.reader_rcf),
    status: String(value.status) as DoseRecord['status'],
  }
}

export function toBackgroundRecord(value: Record<string, unknown>): BackgroundRecord {
  return {
    id: String(value.id),
    time: String(value.time),
    dosimeterId: String(value.dosimeter_id),
    readerId: String(value.reader_id),
    hp10Counts: Number(value.hp10_counts),
    hp007Counts: Number(value.hp007_counts),
    status: 'Ready to Use',
  }
}

export function toDosimeter(value: Record<string, unknown>): Dosimeter {
  return {
    id: String(value.id),
    eccHp10: Number(value.ecc_hp10),
    eccHp007: Number(value.ecc_hp007),
    beginDate: String(value.begin_date),
    endDate: String(value.end_date),
    active: Boolean(value.active),
  }
}

export function fromDosimeter(value: Dosimeter): Record<string, unknown> {
  return {
    id: value.id,
    ecc_hp10: value.eccHp10,
    ecc_hp007: value.eccHp007,
    begin_date: value.beginDate,
    end_date: value.endDate,
    active: value.active,
  }
}

export function toReader(value: Record<string, unknown>): Reader {
  return {
    id: String(value.id),
    rcf: Number(value.rcf),
    beginDate: String(value.begin_date),
    endDate: String(value.end_date),
    active: Boolean(value.active),
  }
}

export function fromReader(value: Reader): Record<string, unknown> {
  return {
    id: value.id,
    rcf: value.rcf,
    begin_date: value.beginDate,
    end_date: value.endDate,
    active: value.active,
  }
}

