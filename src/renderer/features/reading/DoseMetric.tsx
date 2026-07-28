import { CheckCircle2 } from 'lucide-react'
import { t } from '@/content/i18n'
import { formatCounts, formatDose } from '@/lib/format'
import { cn } from '@/lib/utils'

/** Métrica com unidade explícita: dose em mSv ou integral em contagens. */
export function DoseMetric({
  label,
  value,
  unit,
  active,
  settled,
  calibrating,
}: {
  label: string
  value: number | null
  unit: 'mSv' | 'contagens'
  active: boolean
  settled: boolean
  calibrating: boolean
}) {
  return (
    <div
      className={cn(
        'flex flex-1 flex-col gap-1 rounded-2xl border p-3 transition-colors duration-300',
        active
          ? 'border-accent bg-accent-soft/60'
          : 'border-stroke-subtle bg-solid',
      )}
    >
      <div className="flex items-center justify-between gap-2">
        <p className="text-[13px] font-semibold text-ink">{label}</p>
        {settled && value !== null ? (
          <CheckCircle2 className="size-4 text-success" aria-label={t.reading.lastReading} />
        ) : null}
      </div>
      <p className="tnum text-3xl font-bold tracking-tight text-ink">
        {value === null ? '—' : unit === 'mSv' ? formatDose(value) : formatCounts(value)}
        <span className="ml-1.5 text-base font-medium text-ink-muted">{unit}</span>
      </p>
      {active ? (
        <p className="text-xs font-medium text-accent-strong">
          {calibrating ? t.reading.calibrating : t.reading.measurement + '…'}
        </p>
      ) : null}
    </div>
  )
}
