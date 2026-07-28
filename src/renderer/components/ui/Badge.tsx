import type { ReactNode } from 'react'
import { AlertTriangle, CheckCircle2 } from 'lucide-react'
import { t } from '@/content/i18n'
import { cn } from '@/lib/utils'
import type { ReadingStatus } from '@/types/ui'

export type BadgeTone = 'neutral' | 'accent' | 'success' | 'warning' | 'danger' | 'info'

const toneClasses: Record<BadgeTone, string> = {
  neutral: 'bg-ink/8 text-ink',
  accent: 'bg-accent-soft text-accent-strong',
  success: 'bg-success-soft text-success',
  warning: 'bg-warning-soft text-warning',
  danger: 'bg-danger-soft text-danger',
  info: 'bg-info-soft text-info',
}

export function Badge({
  tone = 'neutral',
  children,
  className,
}: {
  tone?: BadgeTone
  children: ReactNode
  className?: string
}) {
  return (
    <span
      className={cn(
        'inline-flex items-center gap-1.5 rounded-full px-2.5 py-1 text-xs font-medium whitespace-nowrap',
        toneClasses[tone],
        className,
      )}
    >
      {children}
    </span>
  )
}

/** Badge semântica de status de leitura: nunca depende apenas de cor. */
export function ReadingStatusBadge({ status, className }: { status: ReadingStatus; className?: string }) {
  if (status === 'Ready to Use') {
    return (
      <Badge tone="success" className={className}>
        <CheckCircle2 className="size-3.5" aria-hidden />
        {t.reading.status.ready}
      </Badge>
    )
  }
  return (
    <Badge tone="warning" className={className}>
      <AlertTriangle className="size-3.5" aria-hidden />
      {t.reading.status.needErase}
    </Badge>
  )
}
