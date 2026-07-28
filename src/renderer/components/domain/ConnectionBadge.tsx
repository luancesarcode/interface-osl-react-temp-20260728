import { Cable, Loader2, Unplug } from 'lucide-react'
import { t } from '@/content/i18n'
import { cn } from '@/lib/utils'
import type { ConnectionStatus } from '@/types/ui'

function connectionConfig(): Record<
  ConnectionStatus,
  { label: string; classes: string; icon: typeof Cable }
> {
  return {
    disconnected: {
      label: t.connection.disconnected,
      classes: 'bg-ink/8 text-ink-muted',
      icon: Unplug,
    },
    connecting: {
      label: t.connection.connecting,
      classes: 'bg-info-soft text-info',
      icon: Loader2,
    },
    connected: {
      label: t.connection.connected,
      classes: 'bg-success-soft text-success',
      icon: Cable,
    },
  }
}

/** Badge de conexão: sempre com ícone + texto, nunca apenas cor. */
export function ConnectionBadge({
  status,
  className,
}: {
  status: ConnectionStatus
  className?: string
}) {
  const { label, classes, icon: Icon } = connectionConfig()[status]
  return (
    <span
      className={cn(
        'inline-flex items-center gap-1.5 rounded-full px-2.5 py-1 text-xs font-medium whitespace-nowrap',
        classes,
        className,
      )}
    >
      <Icon
        className={cn('size-3.5', status === 'connecting' && 'animate-spin-slow')}
        aria-hidden
      />
      {label}
    </span>
  )
}
