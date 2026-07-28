import { useId, useRef, type ReactNode } from 'react'
import { createPortal } from 'react-dom'
import { X } from 'lucide-react'
import { t } from '@/content/i18n'
import { cn } from '@/lib/utils'
import { IconButton } from './Button'
import { useOverlayBehavior } from './Dialog'

/** Painel lateral (sheet) ancorado à direita, com Escape e restauração de foco. */
export function Sheet({
  open,
  onClose,
  title,
  subtitle,
  children,
  footer,
  widthClass = 'max-w-md',
}: {
  open: boolean
  onClose: () => void
  title: string
  subtitle?: string
  children: ReactNode
  footer?: ReactNode
  widthClass?: string
}) {
  const panelRef = useRef<HTMLDivElement>(null)
  const titleId = useId()
  useOverlayBehavior(open, onClose, panelRef)

  if (!open) return null

  return createPortal(
    <div
      className="fixed inset-0 z-50 flex justify-end bg-black/30 animate-fade-in"
      onMouseDown={(event) => {
        if (event.target === event.currentTarget) onClose()
      }}
    >
      <div
        ref={panelRef}
        role="dialog"
        aria-modal="true"
        aria-labelledby={titleId}
        tabIndex={-1}
        className={cn(
          'surface-glass-strong m-3 flex max-h-[calc(100vh-1.5rem)] w-full animate-sheet-in flex-col overflow-hidden rounded-[22px]',
          widthClass,
        )}
      >
        <div className="flex items-start justify-between gap-4 border-b border-stroke-subtle px-5 py-4">
          <div>
            <h2 id={titleId} className="text-lg font-semibold text-ink">
              {title}
            </h2>
            {subtitle ? <p className="text-sm text-ink-muted">{subtitle}</p> : null}
          </div>
          <IconButton label={t.common.close} onClick={onClose} size="sm">
            <X aria-hidden />
          </IconButton>
        </div>
        <div className="min-h-0 flex-1 overflow-y-auto px-5 py-4">{children}</div>
        {footer ? (
          <div className="flex items-center justify-end gap-3 border-t border-stroke-subtle px-5 py-4">
            {footer}
          </div>
        ) : null}
      </div>
    </div>,
    document.body,
  )
}
