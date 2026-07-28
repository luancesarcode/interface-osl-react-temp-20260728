import { getActiveLanguage } from '@/content/i18n'

export function formatDateTime(iso: string): string {
  return new Intl.DateTimeFormat(getActiveLanguage(), {
    day: '2-digit',
    month: '2-digit',
    year: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  }).format(new Date(iso))
}

export function formatDate(iso: string): string {
  if (!iso) return '—'
  return new Intl.DateTimeFormat(getActiveLanguage(), {
    day: '2-digit',
    month: '2-digit',
    year: 'numeric',
  }).format(new Date(`${iso.slice(0, 10)}T00:00:00`))
}

export function formatTime(date: Date = new Date()): string {
  return new Intl.DateTimeFormat(getActiveLanguage(), {
    hour: '2-digit',
    minute: '2-digit',
    second: '2-digit',
  }).format(date)
}

export function formatDose(value: number | null | undefined): string {
  if (value === null || value === undefined) return '—'
  return value.toLocaleString(getActiveLanguage(), {
    minimumFractionDigits: 3,
    maximumFractionDigits: 3,
  })
}

export function formatCounts(value: number): string {
  return value.toLocaleString(getActiveLanguage(), { maximumFractionDigits: 0 })
}

export function formatNumber(value: number): string {
  return value.toLocaleString(getActiveLanguage())
}

export function formatFactor(value: number, digits = 4): string {
  return value.toLocaleString(getActiveLanguage(), {
    minimumFractionDigits: digits,
    maximumFractionDigits: digits,
  })
}

export function formatMs(value: number): string {
  return `${value.toLocaleString(getActiveLanguage())} ms`
}
