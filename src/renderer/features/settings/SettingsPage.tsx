import { useEffect, useState } from 'react'
import { Activity, Check, Clock3, Lightbulb, RotateCcw, SlidersHorizontal, Undo2 } from 'lucide-react'
import { PageHeader } from '@/components/layout/PageHeader'
import { Badge } from '@/components/ui/Badge'
import { Button } from '@/components/ui/Button'
import { TextField } from '@/components/ui/Field'
import { SegmentedControl } from '@/components/ui/SegmentedControl'
import { SliderField, StepperField } from '@/components/ui/SliderField'
import { GlassSurface, SolidSurface } from '@/components/ui/Surface'
import { useToast } from '@/components/ui/Toast'
import { t } from '@/content/i18n'
import { defaultSettings, settingsLimits } from '@/lib/equipment'
import { LockedGate } from '@/features/auth/LockedGate'
import { useAppState } from '@/app/store'
import { getBackendClient } from '@/lib/backendClient'

type SettingsForm = typeof defaultSettings

const MILLISECONDS_PER_SECOND = 1000

function toSeconds(milliseconds: number): number {
  return milliseconds / MILLISECONDS_PER_SECOND
}

function toMilliseconds(seconds: number): number {
  return Math.round(seconds * MILLISECONDS_PER_SECOND)
}

export function SettingsPage() {
  const toast = useToast()
  const appState = useAppState()
  const backend = getBackendClient()
  const [applied, setApplied] = useState<SettingsForm>({ ...defaultSettings })
  const [form, setForm] = useState<SettingsForm>({ ...defaultSettings })

  const dirty = JSON.stringify(form) !== JSON.stringify(applied)

  useEffect(() => {
    if (!backend || !appState.backendReady) return
    void backend
      .getSettings()
      .then((settings) => {
        const mapped: SettingsForm = {
          mode: settings.mode,
          readTimeMs: settings.read_time_ms,
          eraseTimeMs: settings.erase_time_ms,
          pmtGain: settings.pmt_gain,
          readLedPower: settings.read_led_power,
          eraseLedPower: settings.erase_led_power,
          presetName: settings.preset_name,
        }
        setApplied(mapped)
        setForm(mapped)
      })
      .catch((error: unknown) =>
        toast.push({
          title: error instanceof Error ? error.message : String(error),
          tone: 'danger',
        }),
      )
  }, [backend, appState.backendReady])

  function update<K extends keyof SettingsForm>(key: K, value: SettingsForm[K]) {
    setForm((current) => ({ ...current, [key]: value }))
  }

  function apply() {
    if (backend) {
      void backend
        .updateSettings({
          mode: form.mode,
          read_time_ms: form.readTimeMs,
          erase_time_ms: form.eraseTimeMs,
          pmt_gain: form.pmtGain,
          read_led_power: form.readLedPower,
          erase_led_power: form.eraseLedPower,
          preset_name: form.presetName,
        })
        .then(() => {
          setApplied({ ...form })
          toast.push({ title: t.settings.applied, tone: 'success' })
        })
        .catch((error: unknown) =>
          toast.push({
            title: error instanceof Error ? error.message : String(error),
            tone: 'danger',
          }),
        )
      return
    }
    setApplied({ ...form })
    toast.push({ title: t.settings.applied, tone: 'success' })
  }

  function discard() {
    setForm({ ...applied })
    toast.push({ title: t.settings.discarded, tone: 'info' })
  }

  function restoreDefaults() {
    setForm({ ...defaultSettings })
    toast.push({ title: t.settings.restored, tone: 'info' })
  }

  return (
    <div className="mx-auto flex max-w-[1500px] flex-col gap-5 p-5 xl:p-6">
      <PageHeader
        title={t.settings.title}
        subtitle={t.settings.subtitle}
      />

      <LockedGate>
        <div className="flex flex-col gap-4">
          {/* Identificação e modo no mesmo plano operacional. */}
          <GlassSurface className="flex flex-wrap items-end gap-4 rounded-2xl px-4 py-3.5">
            <TextField
              label={t.settings.presetName}
              value={form.presetName}
              onChange={(event) => update('presetName', event.target.value)}
              placeholder={t.settings.presetPlaceholder}
              className="w-64"
            />
            <div className="flex flex-col gap-1">
              <span className="text-[11px] font-semibold text-ink-muted">
                {t.settings.modeLabel}
              </span>
              <SegmentedControl
                label={t.settings.modeLabel}
                value={form.mode}
                onChange={(value) => update('mode', value)}
                size="sm"
                options={[
                  { value: 'automatic', label: t.settings.automatic },
                  { value: 'calibration', label: t.settings.calibration },
                ]}
              />
            </div>
            <span className="max-w-md text-xs leading-relaxed text-ink-muted xl:ml-auto">
              {t.app.serialHint}
            </span>
            <Button variant="secondary" size="sm" onClick={restoreDefaults}>
              <RotateCcw aria-hidden className="size-4" />
              {t.settings.restoreDefaults}
            </Button>
          </GlassSurface>

          <div className="grid grid-cols-1 gap-4 xl:grid-cols-[minmax(0,2fr)_minmax(320px,0.8fr)]">
            <SolidSurface className="flex flex-col gap-4 p-5">
              <div className="flex items-center gap-3 border-b border-stroke-subtle pb-3">
                <div className="flex size-10 items-center justify-center rounded-xl bg-accent-soft text-accent-strong">
                  <SlidersHorizontal className="size-5" aria-hidden />
                </div>
                <div>
                  <h2 className="text-[15px] font-semibold text-ink">
                    {t.settings.parametersCard}
                  </h2>
                  <p className="text-xs text-ink-muted">{t.settings.parametersHint}</p>
                </div>
              </div>

              <div className="grid grid-cols-1 gap-4 lg:grid-cols-2">
                <section className="flex flex-col gap-5 rounded-2xl border border-stroke-subtle bg-solid-subtle p-4">
                  <h3 className="flex items-center gap-2 text-sm font-semibold text-ink">
                    <Clock3 className="size-4 text-accent-strong" aria-hidden />
                    {t.settings.readingCard}
                  </h3>
                  <SliderField
                    label={t.settings.readTime}
                    value={toSeconds(form.readTimeMs)}
                    min={toSeconds(settingsLimits.readTimeMs.min)}
                    max={toSeconds(settingsLimits.readTimeMs.max)}
                    step={toSeconds(settingsLimits.readTimeMs.step)}
                    unit={t.settings.secondsUnit}
                    onChange={(value) => update('readTimeMs', toMilliseconds(value))}
                  />
                  <StepperField
                    label={t.settings.readLedPower}
                    value={form.readLedPower}
                    onChange={(value) => update('readLedPower', value)}
                    hint={t.settings.ledPowerHint[form.readLedPower as 1 | 2 | 3 | 4]}
                  />
                </section>

                <section className="flex flex-col gap-5 rounded-2xl border border-stroke-subtle bg-solid-subtle p-4">
                  <h3 className="flex items-center gap-2 text-sm font-semibold text-ink">
                    <Lightbulb className="size-4 text-warning" aria-hidden />
                    {t.settings.erasingCard}
                  </h3>
                  <SliderField
                    label={t.settings.eraseTime}
                    value={toSeconds(form.eraseTimeMs)}
                    min={toSeconds(settingsLimits.eraseTimeMs.min)}
                    max={toSeconds(settingsLimits.eraseTimeMs.max)}
                    step={toSeconds(settingsLimits.eraseTimeMs.step)}
                    unit={t.settings.secondsUnit}
                    onChange={(value) => update('eraseTimeMs', toMilliseconds(value))}
                  />
                  <StepperField
                    label={t.settings.eraseLedPower}
                    value={form.eraseLedPower}
                    onChange={(value) => update('eraseLedPower', value)}
                    hint={t.settings.ledPowerHint[form.eraseLedPower as 1 | 2 | 3 | 4]}
                  />
                </section>
              </div>
            </SolidSurface>

            <SolidSurface className="flex flex-col gap-4 p-5">
              <div className="flex items-center gap-3 border-b border-stroke-subtle pb-3">
                <div className="flex size-10 items-center justify-center rounded-xl bg-info-soft text-info">
                  <Activity className="size-5" aria-hidden />
                </div>
                <h2 className="text-[15px] font-semibold text-ink">{t.settings.pmtCard}</h2>
              </div>
              <StepperField
                label={t.settings.pmtGain}
                value={form.pmtGain}
                onChange={(value) => update('pmtGain', value)}
                hint={t.settings.pmtGainHint[form.pmtGain as 1 | 2 | 3 | 4]}
              />
              <div className="mt-auto rounded-2xl border border-stroke-subtle bg-solid-subtle p-3.5">
                <p className="mb-2 text-[11px] font-semibold tracking-wide text-ink-muted uppercase">
                  {t.settings.commandPreview}
                </p>
                <code className="block break-all font-mono text-xs leading-relaxed text-ink">
                  #S1%M{form.mode === 'automatic' ? '1' : '2'}G{form.pmtGain}L
                  {String(form.readTimeMs).padStart(5, '0')}P{form.readLedPower}Z
                  {String(form.eraseTimeMs).padStart(5, '0')}Q{form.eraseLedPower}&
                </code>
              </div>
            </SolidSurface>
          </div>

          {/* Barra de confirmação previsível, sem cobrir o conteúdo. */}
          <GlassSurface className="flex flex-wrap items-center gap-3 rounded-2xl px-4 py-3">
            {dirty ? (
              <Badge tone="warning">{t.settings.pendingChanges}</Badge>
            ) : (
              <Badge tone="success">
                <Check className="size-3.5" aria-hidden />
                {t.settings.noPendingChanges}
              </Badge>
            )}
            <div className="ml-auto flex items-center gap-2">
              <Button variant="ghost" size="sm" disabled={!dirty} onClick={discard}>
                <Undo2 aria-hidden className="size-4" />
                {t.settings.discard}
              </Button>
              <Button variant="primary" size="sm" disabled={!dirty} onClick={apply}>
                <Check aria-hidden className="size-4" />
                {t.settings.apply}
              </Button>
            </div>
          </GlassSurface>
        </div>
      </LockedGate>
    </div>
  )
}
