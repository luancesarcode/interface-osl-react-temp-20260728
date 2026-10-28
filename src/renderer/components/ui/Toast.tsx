import {
  createContext,
  useCallback,
  useContext,
  useMemo,
  useRef,
  useState,
  type ReactNode,
} from 'react'
import { AlertTriangle, CheckCircle2, Info, X, XCircle } from 'lucide-react'
import { t } from '@/content/i18n'
import { cn } from '@/lib/utils'
import type { Language, ToastItem } from '@/types/ui'

type ToastInput = Omit<ToastItem, 'id'>

const ToastContext = createContext<{ push: (toast: ToastInput) => void; clear: () => void } | null>(null)

const toneConfig = {
  success: { icon: CheckCircle2, classes: 'text-success' },
  info: { icon: Info, classes: 'text-info' },
  warning: { icon: AlertTriangle, classes: 'text-warning' },
  danger: { icon: XCircle, classes: 'text-danger' },
}

export function ToastProvider({
  children,
  language: _language,
}: {
  children: ReactNode
  language?: Language
}) {
  const [toasts, setToasts] = useState<ToastItem[]>([])
  const nextId = useRef(1)

  const push = useCallback((toast: ToastInput) => {
    const id = nextId.current++
    setToasts((current) => [...current.slice(-3), { ...toast, id }])
    window.setTimeout(() => {
      setToasts((current) => current.filter((item) => item.id !== id))
    }, 4500)
  }, [])

  const clear = useCallback(() => setToasts([]), [])

  const value = useMemo(() => ({ push, clear }), [push, clear])

  return (
    <ToastContext.Provider value={value}>
      {children}
      <div
        aria-live="polite"
        className="pointer-events-none fixed top-12 right-4 z-[70] flex w-80 max-w-[calc(100vw-2rem)] flex-col gap-2"
      >
        {toasts.map((toast) => {
          const config = toneConfig[toast.tone]
          const Icon = config.icon
          return (
            <div
              key={toast.id}
              className="surface-glass-strong pointer-events-auto flex animate-rise items-start gap-3 rounded-2xl p-3.5"
            >
              <Icon className={cn('mt-0.5 size-5 shrink-0', config.classes)} aria-hidden />
              <div className="min-w-0 flex-1">
                <p className="break-all text-sm font-semibold text-ink">{toast.title}</p>
                {toast.description ? (
                  <p className="mt-0.5 break-all text-xs text-ink-muted">{toast.description}</p>
                ) : null}
              </div>
              <button
                aria-label={t.common.close}
                onClick={() => setToasts((current) => current.filter((item) => item.id !== toast.id))}
                className="rounded-lg p-1 text-ink-muted transition-colors duration-200 hover:bg-ink/8 hover:text-ink"
              >
                <X className="size-4" aria-hidden />
              </button>
            </div>
          )
        })}
      </div>
    </ToastContext.Provider>
  )
}

export function useToast() {
  const ctx = useContext(ToastContext)
  if (!ctx) throw new Error('useToast deve ser usado dentro de ToastProvider')
  return ctx
}
