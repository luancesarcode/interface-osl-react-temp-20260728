import { useEffect, useRef, type ReactNode } from 'react'
import { useLocation } from 'react-router-dom'
import { t } from '@/content/i18n'
import { AboutDialog } from '@/features/about/AboutDialog'
import { LoginDialog } from '@/features/auth/LoginDialog'
import { NavigationDock } from './NavigationDock'
import { StatusBar } from './StatusBar'
import { TitleBar } from './TitleBar'

/**
 * Shell da aplicação em cinco zonas: barra de título, dock lateral,
 * cabeçalho de página (nas páginas), área de conteúdo e barra de status.
 */
export function AppShell({ children }: { children: ReactNode }) {
  const location = useLocation()
  const mainRef = useRef<HTMLElement>(null)

  // Ao trocar de rota, o conteúdo volta ao topo.
  useEffect(() => {
    mainRef.current?.scrollTo({ top: 0 })
  }, [location.pathname])

  return (
    <div className="app-canvas flex h-full flex-col">
      <a
        href="#conteudo"
        className="sr-only z-[80] rounded-xl bg-accent-strong px-4 py-2 text-sm font-medium text-white focus:not-sr-only focus:absolute focus:top-2 focus:left-2"
      >
        {t.app.skipToContent}
      </a>

      <TitleBar />

      <div className="flex min-h-0 flex-1">
        <NavigationDock />
        <main
          id="conteudo"
          ref={mainRef}
          tabIndex={-1}
          className="min-w-0 flex-1 overflow-y-auto outline-none"
        >
          {children}
        </main>
      </div>

      <StatusBar />

      <LoginDialog />
      <AboutDialog />
    </div>
  )
}
