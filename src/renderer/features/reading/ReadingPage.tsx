import { useMemo, useState } from 'react'
import {
  AlertTriangle,
  Cable,
  Play,
  ScanBarcode,
  Square,
  Unplug,
  Volume2,
  XCircle,
} from 'lucide-react'
import { useAppDispatch, useAppState } from '@/app/store'
import {
  COMPLETED_STAGES,
  ERROR_STAGES,
  RUNNING_STAGES,
  stageMeta,
} from '@/app/readingMachine'
import { ConnectionBadge } from '@/components/domain/ConnectionBadge'
import { ProcessStepper } from '@/components/domain/ProcessStepper'
import { PageHeader } from '@/components/layout/PageHeader'
import { Button } from '@/components/ui/Button'
import { Dialog } from '@/components/ui/Dialog'
import { TextField } from '@/components/ui/Field'
import { SegmentedControl } from '@/components/ui/SegmentedControl'
import { GlassSurface } from '@/components/ui/Surface'
import { Switch } from '@/components/ui/Switch'
import { t } from '@/content/i18n'
import { calculateCountsFromDoseMsv, DEFAULT_BASELINE_COUNTS } from '@/lib/dose'
import { dosimeterFixtures, readerFixtures } from '@/mocks/fixtures'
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
  const dosimeter =
    dosimeterFixtures.find((item) => item.id === state.barcode) ?? dosimeterFixtures[0]
  const reader = readerFixtures.find((item) => item.active) ?? readerFixtures[0]
  const measurementUnit = mode === 'calibration' ? 'contagens' : 'mSv'
  const hp10DisplayValue =
    mode === 'calibration' && state.dose.hp10Msv !== null
      ? state.dose.hp10Counts ?? calculateCountsFromDoseMsv(
          state.dose.hp10Msv,
          DEFAULT_BASELINE_COUNTS,
          dosimeter.eccHp10,
          reader.rcf,
        )
      : state.dose.hp10Msv
  const hp007DisplayValue =
    mode === 'calibration' && state.dose.hp007Msv !== null
      ? state.dose.hp007Counts ?? calculateCountsFromDoseMsv(
          state.dose.hp007Msv,
          DEFAULT_BASELINE_COUNTS,
          dosimeter.eccHp007,
          reader.rcf,
        )
      : state.dose.hp007Msv

  return (
    <div className="mx-auto flex max-w-[1500px] flex-col gap-4 p-4 xl:p-5">
      <PageHeader
        title={t.reading.title}
        subtitle={t.reading.subtitle}
        actions={
          <>
            <ConnectionBadge status={connection} />
            <SegmentedControl<ReadingMode>
              label={t.reading.modeLabel}
              value={mode}
              onChange={(value) => dispatch({ type: 'SET_MODE', mode: value })}
              disabled={cycleBusy}
              options={[
                { value: 'automatic', label: t.reading.modes.automatic },
                { value: 'calibration', label: t.reading.modes.calibration },
                { value: 'erase', label: t.reading.modes.erase },
              ]}
            />
            {connected ? (
              <Button
                variant="secondary"
                disabled={cycleBusy}
                title={cycleBusy ? t.reading.disconnectLocked : undefined}
                onClick={() => dispatch({ type: 'DISCONNECT' })}
              >
                <Unplug aria-hidden className="size-4" />
                {t.connection.disconnect}
              </Button>
            ) : (
              <Button
                variant="primary"
                loading={connection === 'connecting'}
                onClick={() => dispatch({ type: 'CONNECT' })}
              >
                <Cable aria-hidden className="size-4" />
                {t.connection.connect}
              </Button>
            )}
          </>
        }
      />

      {/* Barra de comandos do ciclo */}
      <GlassSurface className="flex flex-wrap items-center gap-3 rounded-2xl px-4 py-2">
        <Button
          variant="primary"
          size="lg"
          disabled={!canStart}
          onClick={() => dispatch({ type: 'START_CYCLE' })}
        >
          <Play aria-hidden className="size-4.5" />
          {t.reading.start}
        </Button>
        <Button
          variant="danger-ghost"
          size="lg"
          disabled={!canStop}
          onClick={() => setStopConfirmOpen(true)}
        >
          <Square aria-hidden className="size-4" />
          {t.reading.stop}
        </Button>
        <div className="ml-auto flex items-center gap-2.5">
          <Switch
            checked={state.soundEnabled}
            onChange={() => dispatch({ type: 'TOGGLE_SOUND' })}
            label={t.nav.sound}
          />
          <span className="flex items-center gap-1.5 text-sm text-ink-muted">
            <Volume2 className="size-4" aria-hidden />
            {t.nav.sound}
          </span>
        </div>
        {stopping ? (
          <p role="status" className="flex w-full items-center gap-2 text-sm font-medium text-warning">
            <AlertTriangle className="size-4 shrink-0" aria-hidden />
            {t.reading.waitCycleEnd}
          </p>
        ) : state.stopNotice && stage === 'idle' ? (
          <p role="status" className="flex w-full items-center gap-2 text-sm font-medium text-info">
            <AlertTriangle className="size-4 shrink-0" aria-hidden />
            {t.reading.interrupted}
          </p>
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
                activeStep={stageMeta[stage].step}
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
                    {t.reading.demoNote}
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
