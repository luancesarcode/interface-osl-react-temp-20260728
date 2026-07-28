import { useEffect, useId, useRef, type ReactNode } from 'react'
import { createPortal } from 'react-dom'
import { X } from 'lucide-react'
import { t } from '@/content/i18n'
import { cn } from '@/lib/utils'
import { IconButton } from './Button'

const FOCUSABLE =
  'a[href], button:not([disabled]), input:not([disabled]), select:not([disabled]), textarea:not([disabled]), [tabindex]:not([tabindex="-1"])'

/** Comportamento compartilhado de overlays: Escape, focus trap e restauração de foco. */
export function useOverlayBehavior(
  open: boolean,
  onClose: () => void,
  containerRef: React.RefObject<HTMLElement | null>,
) {
  const restoreRef = useRef<HTMLElement | null>(null)

  useEffect(() => {
    if (!open) return
    restoreRef.current = document.activeElement as HTMLElement | null

    const container = containerRef.current
    const focusables = container?.querySelectorAll<HTMLElement>(FOCUSABLE)
    const initial =
      container?.querySelector<HTMLElement>('[data-autofocus]') ?? focusables?.[0] ?? container
    initial?.focus()

    return () => {
      restoreRef.current?.focus?.()
    }
  }, [open, containerRef])

  useEffect(() => {
    if (!open) return
    function onKeyDown(event: KeyboardEvent) {
      if (event.key === 'Escape') {
        event.stopPropagation()
        onClose()
        return
      }
      if (event.key !== 'Tab') return
      const container = containerRef.current
      if (!container) return
      const focusables = Array.from(container.querySelectorAll<HTMLElement>(FOCUSABLE)).filter(
        (el) => el.offsetParent !== null,
      )
      if (focusables.length === 0) return
      const first = focusables[0]
      const last = focusables[focusables.length - 1]
      if (event.shiftKey && document.activeElement === first) {
        event.preventDefault()
        last.focus()
      } else if (!event.shiftKey && document.activeElement === last) {
        event.preventDefault()
        first.focus()
      }
    }
    document.addEventListener('keydown', onKeyDown, true)
    return () => document.removeEventListener('keydown', onKeyDown, true)
  }, [open, onClose, containerRef])
}

export function Dialog({
  open,
  onClose,
  title,
  subtitle,
  icon,
  children,
  footer,
  widthClass = 'max-w-md',
  labelledBy,
}: {
  open: boolean
  onClose: () => void
  title: string
  subtitle?: string
  icon?: ReactNode
  children: ReactNode
  footer?: ReactNode
  widthClass?: string
  labelledBy?: string
}) {
  const panelRef = useRef<HTMLDivElement>(null)
  const generatedTitleId = useId()
  const titleId = labelledBy ?? generatedTitleId
  useOverlayBehavior(open, onClose, panelRef)

  if (!open) return null

  return createPortal(
    <div
      className="fixed inset-0 z-50 flex items-center justify-center overflow-y-auto bg-black/35 p-4 animate-fade-in"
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
          'surface-glass-strong my-auto w-full animate-scale-in p-6',
          'max-h-[calc(100vh-3rem)] overflow-y-auto',
          widthClass,
        )}
      >
        <div className="mb-4 flex items-start justify-between gap-4">
          <div className="flex items-center gap-3">
            {icon ? (
              <div className="flex size-11 shrink-0 items-center justify-center rounded-xl bg-accent-soft text-accent-strong [&_svg]:size-5.5">
                {icon}
              </div>
            ) : null}
            <div>
              <h2 id={titleId} className="text-lg font-semibold text-ink">
                {title}
              </h2>
              {subtitle ? <p className="text-sm text-ink-muted">{subtitle}</p> : null}
            </div>
          </div>
          <IconButton label={t.common.close} onClick={onClose} size="sm">
            <X aria-hidden />
          </IconButton>
        </div>
        <div>{children}</div>
        {footer ? <div className="mt-6 flex items-center justify-end gap-3">{footer}</div> : null}
      </div>
    </div>,
    document.body,
  )
}
