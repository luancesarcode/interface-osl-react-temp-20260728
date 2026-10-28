import { t } from '@/content/i18n'
import { ptBR } from '@/content/pt-BR'
import type { LoginWarning, OslBackendApi } from '../../shared/backend-contract'
import type { BackgroundRecord, DoseRecord, Dosimeter, Reader } from '@/types/ui'

export function getBackendClient(): OslBackendApi | null {
  return window.electronAPI?.backend ?? null
}

/*
 * O Electron entrega erros do ipcMain como
 * "Error invoking remote method 'backend:request': CODIGO: mensagem".
 * O backend define o nome do erro com o código da falha (ex.: AUTH_REQUIRED).
 */
const REMOTE_PREFIX = /^Error invoking remote method '[^']+':\s*/
const CODED_MESSAGE = /^(?:Error:\s*)?([A-Z][A-Z0-9_]{2,}):\s*([\s\S]*)$/

function parseBackendError(error: unknown): { code: string | null; message: string } {
  const raw = error instanceof Error ? error.message : String(error)
  const text = raw.replace(REMOTE_PREFIX, '')
  const named = error instanceof Error && /^[A-Z][A-Z0-9_]{2,}$/.test(error.name) ? error.name : null
  const match = CODED_MESSAGE.exec(text)
  if (match) return { code: match[1], message: match[2].trim() }
  return { code: named, message: text.replace(/^Error:\s*/, '').trim() }
}

export function backendErrorCode(error: unknown): string | null {
  return parseBackendError(error).code
}

/** Mensagem no idioma da interface quando o código é conhecido; senão, a do backend. */
export function localizedBackendError(error: unknown): string {
  const { code, message } = parseBackendError(error)
  const known = t.auth.errors as unknown as Record<string, string | undefined>
  return (code && code in ptBR.auth.errors && known[code]) || message
}

export function localizedWarning(warning: LoginWarning): string {
  const known = t.auth.warnings as unknown as Record<string, string | undefined>
  const text = warning.code in ptBR.auth.warnings ? known[warning.code] : undefined
  if (!text) return warning.message
  // Falha de vínculo traz o motivo informado pela API.
  return warning.code === 'RAD_LINK_FAILED' ? `${text} ${warning.message}` : text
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

