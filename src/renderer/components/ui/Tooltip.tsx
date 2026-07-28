import {
  cloneElement,
  isValidElement,
  useEffect,
  useId,
  useRef,
  useState,
  type ReactElement,
  type ReactNode,
} from 'react'
import { cn } from '@/lib/utils'

/**
 * Tooltip complementar (hover/focus). Nunca carrega informação essencial.
 * Envolve um único elemento interativo.
 */
export function Tooltip({
  content,
  children,
  side = 'top',
  className,
  bubbleClassName,
  delayMs = 0,
}: {
  content: string
  children: ReactNode
  side?: 'top' | 'bottom' | 'left' | 'right'
  className?: string
  /** Classes aplicadas somente à bolha do tooltip (ex.: ocultar em telas largas). */
  bubbleClassName?: string
  /** Atraso de abertura no mouse. O foco por teclado permanece imediato. */
  delayMs?: number
}) {
  const id = useId()
  const [open, setOpen] = useState(false)
  const openTimer = useRef<number | null>(null)

  const cancelPendingOpen = () => {
    if (openTimer.current !== null) {
      window.clearTimeout(openTimer.current)
      openTimer.current = null
    }
  }

  const openFromPointer = () => {
    cancelPendingOpen()
    if (delayMs <= 0) {
      setOpen(true)
      return
    }

    openTimer.current = window.setTimeout(() => {
      openTimer.current = null
      setOpen(true)
    }, delayMs)
  }

  const closeTooltip = () => {
    cancelPendingOpen()
    setOpen(false)
  }

  const openFromFocus = () => {
    cancelPendingOpen()
    setOpen(true)
  }

  useEffect(() => () => cancelPendingOpen(), [])

  const describedChild = isValidElement<{ 'aria-describedby'?: string }>(children)
    ? cloneElement(children as ReactElement<{ 'aria-describedby'?: string }>, {
        'aria-describedby': [children.props['aria-describedby'], id].filter(Boolean).join(' '),
      })
    : children
  const position = {
    top: 'bottom-full left-1/2 -translate-x-1/2 mb-2',
    bottom: 'top-full left-1/2 -translate-x-1/2 mt-2',
    left: 'right-full top-1/2 -translate-y-1/2 mr-2',
    right: 'left-full top-1/2 -translate-y-1/2 ml-2',
  }[side]

  return (
    <span
      className={cn('relative inline-flex', className)}
      onPointerEnter={openFromPointer}
      onPointerLeave={closeTooltip}
      onPointerCancel={closeTooltip}
      onFocus={openFromFocus}
      onBlur={closeTooltip}
    >
      {describedChild}
      <span
        id={id}
        role="tooltip"
        aria-hidden={!open}
        className={cn(
          'pointer-events-none absolute z-50 w-max max-w-56 rounded-lg bg-ink px-2.5 py-1.5 text-center text-xs font-medium text-canvas transition-opacity duration-150',
          open ? 'visible opacity-100' : 'invisible opacity-0',
          position,
          bubbleClassName,
        )}
      >
        {content}
      </span>
    </span>
  )
}
