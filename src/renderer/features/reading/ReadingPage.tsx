import { useMemo, useState } from 'react'
import {
  AlertTriangle,
  Cable,
  Gauge,
  Play,
  ScanBarcode,
  Square,
  Unplug,
  XCircle,
} from 'lucide-react'
import { useAppDispatch, useAppState } from '@/app/store'
import {
  COMPLETED_STAGES,
  ERROR_STAGES,
  RUNNING_STAGES,
  stageStep,
} from '@/app/readingMachine'
import { ConnectionBadge } from '@/components/domain/ConnectionBadge'
import { ProcessStepper } from '@/components/domain/ProcessStepper'
import { PageHeader } from '@/components/layout/PageHeader'
import { Button } from '@/components/ui/Button'
import { Dialog } from '@/components/ui/Dialog'
import { TextField } from '@/components/ui/Field'
import { Select } from '@/components/ui/Select'
import { SegmentedControl } from '@/components/ui/SegmentedControl'
import { GlassSurface } from '@/components/ui/Surface'
import { t } from '@/content/i18n'
import { formatNumber } from '@/lib/format'
import { useSerialConnection } from '@/lib/serialConnection'
import { baudRateFixtures } from '@/lib/equipment'
import type { ReadingMode } from '@/types/ui'
import { DoseMetric } from './DoseMetric'
import { ReaderIllustration } from './ReaderIllustration'
import { RecentResultsTable } from './RecentResultsTable'
import { WelcomeState } from './WelcomeState'

export function ReadingPage() {
  const stepLabels = [
    t.reading.steps.preparation,
    t.reading.steps.feeding,
    t.reading.steps.identification,
    t.reading.steps.measurement,
    t.reading.steps.erasing,
    t.reading.steps.finishing,
  ]
  const state = useAppState()
  const dispatch = useAppDispatch()
  const serial = useSerialConnection()
  const [stopConfirmOpen, setStopConfirmOpen] = useState(false)

  const { connection, readingStage: stage, mode } = state
  const connected = connection === 'connected'
  const running = RUNNING_STAGES.includes(stage)
  const stopping = stage === 'stopping'
  const isError = ERROR_STAGES.includes(stage)
  const isCompleted = COMPLETED_STAGES.includes(stage)
  const canStart = connected && (stage === 'idle' || isCompleted)
  const canStop = running
  const cycleBusy = running || stopping

  const stageInfo = t.reading.stage[stage]
  const stepperStatus = isError ? 'error' : isCompleted ? 'done' : running || stopping ? 'running' : 'idle'

  const announcement = useMemo(
    () => `${stageInfo.title}. ${stageInfo.message}`,
    [stageInfo],
  )
  const measurementUnit = mode === 'calibration' ? 'contagens' : 'mSv'
  const hp10DisplayValue =
    mode === 'calibration' && state.dose.hp10Msv !== null
      ? state.dose.hp10Counts ?? null
      : state.dose.hp10Msv
  const hp007DisplayValue =
    mode === 'calibration' && state.dose.hp007Msv !== null
      ? state.dose.hp007Counts ?? null
      : state.dose.hp007Msv

  return (
    <div className="mx-auto flex max-w-[1500px] flex-col gap-5 p-4 xl:p-5">
      <PageHeader
        title={t.reading.title}
        subtitle={t.reading.subtitle}
        actions={<ConnectionBadge status={connection} />}
      />

      {state.backendError ? (
        <div
          role="alert"
          className="flex items-start gap-3 rounded-2xl border border-danger/40 bg-danger-soft px-4 py-3 text-sm font-medium text-danger"
        >
          <XCircle className="mt-0.5 size-5 shrink-0" aria-hidden />
          <span>{state.backendError}</span>
        </div>
      ) : null}

      {/* Barra operacional compacta, coerente com a tela de Manutenção. */}
      <GlassSurface className="overflow-hidden rounded-2xl">
        <div className="flex flex-wrap items-end gap-3 px-4 py-3.5">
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

          {connected ? (
            <Button
              variant="secondary"
              disabled={cycleBusy}
              title={cycleBusy ? t.reading.disconnectLocked : undefined}
              onClick={() => dispatch({ type: 'DISCONNECT' })}
              className="mb-px"
            >
              <Unplug aria-hidden className="size-4" />
              {t.connection.disconnect}
            </Button>
          ) : (
            <Button
              variant="primary"
              loading={connection === 'connecting'}
              onClick={() => dispatch({ type: 'CONNECT', ...serial.options })}
              className="mb-px"
            >
              <Cable aria-hidden className="size-4" />
              {t.connection.connect}
            </Button>
          )}

          <div className="hidden h-10 w-px self-end bg-stroke-subtle xl:block" aria-hidden />

          <div className="flex flex-col gap-1">
            <span className="flex items-center gap-1.5 text-[11px] font-semibold text-ink-muted">
              <Gauge className="size-4" aria-hidden />
              {t.reading.modeLabel}
            </span>
            <SegmentedControl<ReadingMode>
              label={t.reading.modeLabel}
              value={mode}
              onChange={(value) => dispatch({ type: 'SET_MODE', mode: value })}
              disabled={cycleBusy}
              size="sm"
              options={[
                { value: 'automatic', label: t.reading.modes.automatic },
                { value: 'calibration', label: t.reading.modes.calibration },
                { value: 'erase', label: t.reading.modes.erase },
              ]}
            />
          </div>

          <div className="ml-auto flex items-center gap-2">
            <Button
              variant="primary"
              disabled={!canStart}
              onClick={() => dispatch({ type: 'START_CYCLE' })}
              className="min-w-28 shadow-[0_8px_24px_rgba(20,121,255,0.16)]"
            >
              <Play aria-hidden className="size-4" />
              {t.reading.start}
            </Button>
            <Button
              variant="danger"
              disabled={!canStop}
              onClick={() => setStopConfirmOpen(true)}
              className="min-w-24"
            >
              <Square aria-hidden className="size-4" />
              {t.reading.stop}
            </Button>
          </div>
        </div>

        {stopping || (state.stopNotice && stage === 'idle') ? (
          <div className="border-t border-stroke-subtle bg-solid-subtle/35 px-4 py-2.5">
          {stopping ? (
              <p role="status" className="flex items-center gap-2 text-sm font-medium text-warning">
              <AlertTriangle className="size-4 shrink-0" aria-hidden />
              {t.reading.waitCycleEnd}
            </p>
            ) : (
              <p role="status" className="flex items-center gap-2 text-sm font-medium text-info">
              <AlertTriangle className="size-4 shrink-0" aria-hidden />
              {t.reading.interrupted}
            </p>
            )}
          </div>
        ) : null}
      </GlassSurface>

      <div className="grid grid-cols-1 items-start gap-4 xl:grid-cols-2">
        <div className="flex min-w-0 flex-col gap-4">
          {!connected ? (
            <WelcomeState />
          ) : (
            <GlassSurface className="flex flex-col gap-4 p-4">
              {/* Região de anúncio da etapa atual */}
              <div aria-live="polite" role="status" className="flex items-start justify-between gap-4">
                <div>
                  <p className="text-xs font-semibold tracking-wide text-ink-muted uppercase">
                    {t.reading.currentStep}
                  </p>
                  <h2 className="mt-0.5 text-xl font-bold tracking-tight text-ink">
                    {stageInfo.title}
                  </h2>
                  <p className="mt-0.5 text-sm text-ink-muted">{stageInfo.message}</p>
                </div>
                <span className="sr-only">{announcement}</span>
              </div>

              <ProcessStepper
                steps={stepLabels}
                activeStep={stageStep[stage]}
                status={stepperStatus}
                label={t.reading.cycleProgress}
              />

              {isError ? (
                <div
                  role="alert"
                  className="flex flex-wrap items-center gap-3 rounded-2xl border border-danger/40 bg-danger-soft px-4 py-3"
                >
                  <XCircle className="size-5 shrink-0 text-danger" aria-hidden />
                  <p className="min-w-0 flex-1 text-sm font-medium text-danger">
                    {stageInfo.message}
                  </p>
                  <Button
                    variant="danger"
                    size="sm"
                    onClick={() => dispatch({ type: 'RESET_TO_IDLE' })}
                  >
                    {t.reading.acknowledge}
                  </Button>
                </div>
              ) : null}

              <div className="flex flex-wrap items-center gap-5">
                <ReaderIllustration running={running} />
                <div className="min-w-56 flex-1">
                  <TextField
                    label={t.reading.barcodeLabel}
                    value={state.barcode}
                    onChange={(event) => dispatch({ type: 'SET_BARCODE', barcode: event.target.value })}
                    placeholder={t.reading.barcodePlaceholder}
                    readOnly={running}
                    inputMode="numeric"
                    maxLength={10}
                    className="h-11 text-base font-semibold tracking-widest"
                    aria-describedby="barcode-icon"
                  />
                  <p id="barcode-icon" className="mt-2 flex items-center gap-1.5 text-xs text-ink-muted">
                    <ScanBarcode className="size-4" aria-hidden />
                    {t.reading.equipmentNote}
                  </p>
                </div>
              </div>
            </GlassSurface>
          )}

          {/* Medição Hp(10) e Hp(0.07) */}
          <GlassSurface className="flex flex-col gap-2 p-3.5">
            <div className="flex items-baseline justify-between">
              <h2 className="text-[15px] font-semibold text-ink">
                {mode === 'calibration' ? t.reading.calibrating : t.reading.measurement}
              </h2>
              <span className="text-xs text-ink-muted">{measurementUnit}</span>
            </div>
            <div className="flex flex-col gap-3 sm:flex-row">
              <DoseMetric
                label="Hp(10)"
                value={hp10DisplayValue}
                unit={measurementUnit}
                active={stage === 'reading-hp10'}
                settled={isCompleted}
                calibrating={mode === 'calibration'}
              />
              <DoseMetric
                label="Hp(0.07)"
                value={hp007DisplayValue}
                unit={measurementUnit}
                active={stage === 'reading-hp007'}
                settled={isCompleted}
                calibrating={mode === 'calibration'}
              />
            </div>
          </GlassSurface>
        </div>

        <RecentResultsTable />
      </div>

      <Dialog
        open={stopConfirmOpen}
        onClose={() => setStopConfirmOpen(false)}
        title={t.reading.stopConfirmTitle}
        icon={<AlertTriangle aria-hidden />}
        footer={
          <>
            <Button variant="ghost" onClick={() => setStopConfirmOpen(false)}>
              {t.results.cancel}
            </Button>
            <Button
              variant="danger"
              data-autofocus
              onClick={() => {
                dispatch({ type: 'STOP_CYCLE' })
                setStopConfirmOpen(false)
              }}
            >
              <Square aria-hidden className="size-4" />
              {t.reading.stopConfirmAction}
            </Button>
          </>
        }
      >
        <p className="text-sm text-ink">{t.reading.stopConfirmMessage}</p>
      </Dialog>
    </div>
  )
}
