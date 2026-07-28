import { FlaskConical, PanelsTopLeft } from 'lucide-react'
import { NavLink } from 'react-router-dom'
import { useAppDispatch, useAppState } from '@/app/store'
import { ConnectionBadge } from '@/components/domain/ConnectionBadge'
import { ScenarioPicker } from '@/components/domain/ScenarioPicker'
import { t } from '@/content/i18n'

/** Barra de status discreta e persistente. */
export function StatusBar() {
  const state = useAppState()
  const dispatch = useAppDispatch()

  return (
    <footer className="z-30 flex h-8 shrink-0 items-center gap-3 border-t border-stroke-subtle bg-glass px-3 text-[11px]">
      <span className="inline-flex items-center gap-1.5 font-medium text-accent-strong">
        <FlaskConical className="size-3.5" aria-hidden />
        {state.backendMode === 'demo' ? 'DEMONSTRAÇÃO' : 'HARDWARE'}
      </span>
      <span className="hidden text-ink-muted sm:inline">
        {window.electronAPI?.backend
          ? state.backendError ?? (state.backendReady ? 'Backend Python ativo' : 'Iniciando backend…')
          : 'Mock visual local'}
      </span>
      <div className="ml-auto flex items-center gap-3">
        {window.electronAPI?.backend ? (
          <label className="flex items-center gap-1 text-ink-muted">
            <span>Fonte:</span>
            <select
              value={state.backendMode}
              disabled={state.connection !== 'disconnected'}
              onChange={(event) =>
                dispatch({
                  type: 'CHANGE_BACKEND_MODE',
                  mode: event.target.value as 'demo' | 'hardware',
                })
              }
              className="h-6.5 rounded-md border border-stroke-subtle bg-solid px-1.5 text-[11px] text-ink"
              aria-label="Fonte do equipamento"
            >
              <option value="demo">Demonstração</option>
              <option value="hardware">Hardware</option>
            </select>
          </label>
        ) : null}
        {import.meta.env.DEV ? (
          <NavLink
            to="/componentes"
            aria-label={t.app.openComponentCatalog}
            title={t.app.componentCatalog}
            className="inline-flex items-center gap-1 rounded-md px-1.5 py-0.5 font-medium text-ink-muted transition-colors hover:bg-ink/8 hover:text-ink"
          >
            <PanelsTopLeft className="size-3.5" aria-hidden />
            <span className="hidden sm:inline">UI</span>
          </NavLink>
        ) : null}
        <ScenarioPicker />
        <ConnectionBadge status={state.connection} className="px-2 py-0.5 text-[11px]" />
        <span className="tnum font-medium text-ink-muted">{t.statusBar.version}</span>
      </div>
    </footer>
  )
}
