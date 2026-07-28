import { HashRouter, Navigate, Route, Routes } from 'react-router-dom'
import { AppShell } from '@/components/layout/AppShell'
import { ToastProvider } from '@/components/ui/Toast'
import { AutotestPage } from '@/features/diagnostics/AutotestPage'
import { CatalogPage } from '@/features/catalog/CatalogPage'
import { MaintenancePage } from '@/features/maintenance/MaintenancePage'
import { ReadingPage } from '@/features/reading/ReadingPage'
import { ResultsPage } from '@/features/results/ResultsPage'
import { SettingsPage } from '@/features/settings/SettingsPage'
import { ComponentCatalogPage } from '@/features/dev/ComponentCatalogPage'
import { AppProvider, useAppState } from './store'

export default function App() {
  return (
    <AppProvider>
      <LocalizedApplication />
    </AppProvider>
  )
}

function LocalizedApplication() {
  const { language } = useAppState()

  return (
    <ToastProvider language={language}>
      <HashRouter>
        <AppShell>
          <Routes>
            <Route path="/" element={<Navigate to="/leitura" replace />} />
            <Route path="/leitura" element={<ReadingPage />} />
            <Route path="/resultados" element={<ResultsPage />} />
            <Route path="/autoteste" element={<AutotestPage />} />
            <Route path="/configuracoes" element={<SettingsPage />} />
            <Route path="/manutencao" element={<MaintenancePage />} />
            <Route path="/catalogo" element={<CatalogPage />} />
            {import.meta.env.DEV ? (
              <Route path="/componentes" element={<ComponentCatalogPage />} />
            ) : null}
            <Route path="*" element={<Navigate to="/leitura" replace />} />
          </Routes>
        </AppShell>
      </HashRouter>
    </ToastProvider>
  )
}
