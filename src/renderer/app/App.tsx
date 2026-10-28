import { HashRouter, Navigate, Route, Routes } from 'react-router-dom'
import { AppShell } from '@/components/layout/AppShell'
import { ToastProvider } from '@/components/ui/Toast'
import { AccountPage } from '@/features/account/AccountPage'
import { AuthGate } from '@/features/auth/AuthGate'
import { AutotestPage } from '@/features/diagnostics/AutotestPage'
import { MaintenancePage } from '@/features/maintenance/MaintenancePage'
import { ReadingPage } from '@/features/reading/ReadingPage'
import { ResultsPage } from '@/features/results/ResultsPage'
import { SettingsPage } from '@/features/settings/SettingsPage'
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
      <AuthGate>
        <HashRouter>
          <AppShell>
            <Routes>
              <Route path="/" element={<Navigate to="/leitura" replace />} />
              <Route path="/leitura" element={<ReadingPage />} />
              <Route path="/resultados" element={<ResultsPage />} />
              <Route path="/autoteste" element={<AutotestPage />} />
              <Route path="/configuracoes" element={<SettingsPage />} />
              <Route path="/manutencao" element={<MaintenancePage />} />
              <Route path="/conta" element={<AccountPage />} />
              <Route path="*" element={<Navigate to="/leitura" replace />} />
            </Routes>
          </AppShell>
        </HashRouter>
      </AuthGate>
    </ToastProvider>
  )
}
