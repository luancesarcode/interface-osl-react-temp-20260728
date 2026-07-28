import { AlertTriangle, CheckCircle2, CircleDashed, Loader2, XCircle } from 'lucide-react'
import { t } from '@/content/i18n'
import { formatNumber } from '@/lib/format'
import { cn } from '@/lib/utils'
import type { DiagnosticResult, DiagnosticStatus } from '@/types/ui'

/** Card de diagnóstico: valor, unidade, referência esperada e estado semântico. */
export function DiagnosticCard({ result }: { result: DiagnosticResult }) {
  const statusConfig: Record<
    DiagnosticStatus,
    { label: string; icon: typeof CheckCircle2; classes: string }
  > = {
    pending: { label: t.autotest.status.pending, icon: CircleDashed, classes: 'text-ink-muted' },
    running: { label: t.autotest.status.running, icon: Loader2, classes: 'text-info' },
    ok: { label: t.autotest.status.approved, icon: CheckCircle2, classes: 'text-success' },
    warning: { label: t.autotest.status.warning, icon: AlertTriangle, classes: 'text-warning' },
    fail: { label: t.autotest.status.failure, icon: XCircle, classes: 'text-danger' },
  }
  const config = statusConfig[result.status]
  const Icon = config.icon

  return (
    <div
      className={cn(
        'flex flex-col gap-2 rounded-2xl border bg-solid p-4 transition-colors duration-300',
        result.status === 'fail' && 'border-danger/50',
        result.status === 'warning' && 'border-warning/50',
        result.status === 'ok' && 'border-success/40',
        (result.status === 'pending' || result.status === 'running') && 'border-stroke-subtle',
      )}
    >
      <div className="flex items-start justify-between gap-2">
        <p className="text-[13px] leading-snug font-semibold text-ink">{result.name}</p>
        <span className={cn('inline-flex items-center gap-1 text-xs font-medium', config.classes)}>
          <Icon
            className={cn('size-4', result.status === 'running' && 'animate-spin-slow')}
            aria-hidden
          />
          {config.label}
        </span>
      </div>
      <p className="tnum font-bold tracking-tight text-ink">
        {result.value !== null ? (
          <span className="text-3xl">
            {formatNumber(result.value)}
            {result.unit ? (
              <span className="ml-1.5 text-sm font-medium text-ink-muted">{result.unit}</span>
            ) : null}
          </span>
        ) : result.note ? (
          <span className="text-xl leading-snug">{result.note}</span>
        ) : (
          <span className="text-3xl">—</span>
        )}
      </p>
      <p className="text-xs text-ink-muted">{result.reference}</p>
      {result.value !== null && result.note && (result.status === 'warning' || result.status === 'fail') ? (
        <p className={cn('text-xs font-medium', config.classes)}>{result.note}</p>
      ) : null}
    </div>
  )
}
