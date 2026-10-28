import { useEffect, useState } from 'react'
import { Cable, HeartPulse, RotateCcw, Unplug } from 'lucide-react'
import { useAppDispatch, useAppState } from '@/app/store'
import { ConnectionBadge } from '@/components/domain/ConnectionBadge'
import { ProcessStepper } from '@/components/domain/ProcessStepper'
import { PageHeader } from '@/components/layout/PageHeader'
import { Button } from '@/components/ui/Button'
import { Select } from '@/components/ui/Select'
import { GlassSurface } from '@/components/ui/Surface'
import { t } from '@/content/i18n'
import { getBackendClient } from '@/lib/backendClient'
import { formatNumber } from '@/lib/format'
import { useSerialConnection } from '@/lib/serialConnection'
import {
  baudRateFixtures,
  pendingDiagnosticFixtures,
} from '@/lib/equipment'
import type { DiagnosticResult } from '@/types/ui'
import { DiagnosticCard } from './DiagnosticCard'

type Phase = 'idle' | 'running' | 'done'

export function AutotestPage() {
  const steps = [
    t.autotest.steps.preparation,
    t.autotest.steps.pmt,
    t.autotest.steps.readLed,
    t.autotest.steps.eraseLed,
    t.autotest.steps.refLight,
    t.autotest.steps.motors,
    t.autotest.steps.conclusion,
  ]
  const appState = useAppState()
  const dispatch = useAppDispatch()
  const backend = getBackendClient()
  const serial = useSerialConnection()
  const connection = appState.connection
  const [phase, setPhase] = useState<Phase>('idle')
  const [activeStep, setActiveStep] = useState(0)
  const [results, setResults] = useState<DiagnosticResult[]>(pendingDiagnosticFixtures())

  useEffect(() => {
    if (!backend) return
    return backend.onEvent((event) => {
      if (event.name !== 'autotest.updated') return
      const nextResults = Array.isArray(event.data.results)
        ? (event.data.results as Array<Record<string, unknown>>).map((item) => ({
            key: String(item.key),
            name: String(item.name),
            value: item.value === null || item.value === undefined ? null : Number(item.value),
            unit: String(item.unit ?? ''),
            reference: String(item.reference ?? ''),
            status: String(item.status) as DiagnosticResult['status'],
          }))
        : []
      setResults(nextResults)
      const finished = nextResults.filter((item) => item.status !== 'running' && item.status !== 'pending').length
      setActiveStep(event.data.status === 'completed' ? 6 : Math.min(5, finished + 1))
      setPhase(event.data.status === 'completed' ? 'done' : 'running')
    })
  }, [backend])

  function connect() {
    dispatch({ type: 'CONNECT', ...serial.options })
  }

  function disconnect() {
    dispatch({ type: 'DISCONNECT' })
    setPhase('idle')
    setActiveStep(0)
    setResults(pendingDiagnosticFixtures())
  }

  function start() {
    if (backend) {
      setPhase('running')
      setActiveStep(0)
      setResults(pendingDiagnosticFixtures())
      void backend.startAutotest().catch(() => setPhase('idle'))
    }
  }

  const hasFail = results.some((r) => r.status === 'fail')
  const hasWarning = results.some((r) => r.status === 'warning')
  const summary = phase !== 'done' ? null : hasFail ? 'fail' : hasWarning ? 'warning' : 'ok'

  return (
    <div className="mx-auto flex max-w-[1500px] flex-col gap-5 p-5 xl:p-6">
      <PageHeader
        title={t.autotest.title}
        subtitle={t.autotest.subtitle}
        actions={<ConnectionBadge status={connection} />}
      />

      {/* Faixa de conexão */}
      <GlassSurface className="flex flex-wrap items-end gap-3 rounded-2xl px-4 py-3.5">
        <Select
          label={t.connection.port}
          value={serial.port}
          onChange={(event) => serial.setPort(event.target.value)}
          options={serial.ports.map((port) => ({ value: port, label: port }))}
          disabled={connection !== 'disconnected'}
          className="w-32"
        />
        <Select
          label={t.connection.baudRate}
          value={serial.baud}
          onChange={(event) => serial.setBaud(event.target.value)}
          options={baudRateFixtures.map((baud) => ({
            value: String(baud),
            label: formatNumber(baud),
          }))}
          disabled={connection !== 'disconnected'}
          className="w-36"
        />
        {connection === 'connected' ? (
          <Button variant="secondary" onClick={disconnect} className="mb-px">
            <Unplug aria-hidden className="size-4" />
            {t.connection.disconnect}
          </Button>
        ) : (
          <Button
            variant="secondary"
            loading={connection === 'connecting'}
            onClick={connect}
            className="mb-px"
          >
            <Cable aria-hidden className="size-4" />
            {t.connection.connect}
          </Button>
        )}
        <div className="ml-auto flex items-center gap-3">
          {phase === 'running' ? (
            <Button variant="primary" loading>
              {t.autotest.running}
            </Button>
          ) : (
            <Button
              variant="primary"
              disabled={!backend || connection !== 'connected'}
              title={connection !== 'connected' ? t.autotest.connectFirst : undefined}
              onClick={start}
            >
              {phase === 'done' ? (
                <RotateCcw aria-hidden className="size-4" />
              ) : (
                <HeartPulse aria-hidden className="size-4" />
              )}
              {phase === 'done' ? t.autotest.runAgain : t.autotest.start}
            </Button>
          )}
        </div>
      </GlassSurface>

      {/* Progresso por etapas */}
      <GlassSurface className="px-5 py-4">
        <ProcessStepper
          steps={steps}
          activeStep={activeStep}
          status={
            phase === 'done'
              ? hasFail
                ? 'error'
                : 'done'
              : phase === 'running'
                ? 'running'
                : 'idle'
          }
          label={t.autotest.progress}
        />
      </GlassSurface>

      {/* Cards de diagnóstico */}
      <div
        className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-3"
        aria-live="polite"
      >
        {results.map((result) => (
          <DiagnosticCard key={result.key} result={result} />
        ))}

        {/* Resumo final */}
        <GlassSurface
          className="flex flex-col justify-center gap-1.5 rounded-2xl p-4 sm:col-span-2 xl:col-span-1"
          role={summary ? 'status' : undefined}
        >
          {summary === null ? (
            <>
              <p className="text-[13px] font-semibold text-ink">{t.autotest.title}</p>
              <p className="text-sm text-ink-muted">{t.autotest.pendingHint}</p>
            </>
          ) : summary === 'ok' ? (
            <>
              <p className="flex items-center gap-2 text-[15px] font-bold text-success">
                {t.autotest.summaryApproved}
              </p>
              <p className="text-sm text-ink-muted">{t.autotest.summaryApprovedHint}</p>
            </>
          ) : summary === 'warning' ? (
            <>
              <p className="flex items-center gap-2 text-[15px] font-bold text-warning">
                {t.autotest.summaryWarning}
              </p>
              <p className="text-sm text-ink-muted">{t.autotest.summaryWarningHint}</p>
            </>
          ) : (
            <>
              <p className="flex items-center gap-2 text-[15px] font-bold text-danger">
                {t.autotest.summaryFailed}
              </p>
              <p className="text-sm text-ink-muted">{t.autotest.summaryFailedHint}</p>
            </>
          )}
        </GlassSurface>
      </div>
    </div>
  )
}
