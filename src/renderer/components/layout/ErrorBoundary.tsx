import { Component, type ErrorInfo, type ReactNode } from 'react'
import { t } from '@/content/i18n'

/** Evita a janela em branco: um erro de renderização mostra uma tela com opção de recarregar. */
export class ErrorBoundary extends Component<{ children: ReactNode }, { failed: boolean }> {
  state = { failed: false }

  static getDerivedStateFromError() {
    return { failed: true }
  }

  componentDidCatch(error: Error, info: ErrorInfo) {
    console.error('[renderer] Falha de renderização', error, info.componentStack)
  }

  render() {
    if (!this.state.failed) return this.props.children
    return (
      <div role="alert" className="app-canvas flex h-full flex-col items-center justify-center gap-4 p-6 text-center">
        <h1 className="text-xl font-bold text-ink">{t.auth.crashTitle}</h1>
        <p className="max-w-md text-sm text-ink-muted">{t.auth.crashMessage}</p>
        <button
          type="button"
          onClick={() => window.location.reload()}
          className="h-10 rounded-xl bg-accent-strong px-4 text-sm font-medium text-white"
        >
          {t.auth.reload}
        </button>
      </div>
    )
  }
}
