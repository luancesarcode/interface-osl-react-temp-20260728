import { useEffect, useState } from 'react'
import { Check, FolderOpen, RotateCcw, Save, Undo2 } from 'lucide-react'
import { PageHeader } from '@/components/layout/PageHeader'
import { Badge } from '@/components/ui/Badge'
import { Button } from '@/components/ui/Button'
import { TextField } from '@/components/ui/Field'
import { SegmentedControl } from '@/components/ui/SegmentedControl'
import { SliderField, StepperField } from '@/components/ui/SliderField'
import { GlassSurface, SolidSurface } from '@/components/ui/Surface'
import { useToast } from '@/components/ui/Toast'
import { t } from '@/content/i18n'
import { defaultSettings, settingsLimits } from '@/mocks/fixtures'
import { LockedGate } from '@/features/auth/LockedGate'
import { useAppState } from '@/app/store'
import { getBackendClient } from '@/lib/backendClient'

type SettingsForm = typeof defaultSettings

export function SettingsPage() {
  const toast = useToast()
  const appState = useAppState()
  const { adminUnlocked } = appState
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
  }, [backend, appState.backendReady, appState.backendMode])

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
        actions={
          <SegmentedControl
            label={t.settings.modeLabel}
            value={form.mode}
            onChange={(value) => update('mode', value)}
            disabled={!adminUnlocked}
            options={[
              { value: 'automatic', label: t.settings.automatic },
              { value: 'calibration', label: t.settings.calibration },
            ]}
          />
        }
      />

      <LockedGate area="settings">
        <div className="flex flex-col gap-5 pb-24">
          {/* Barra de presets (simulada, sem IPC) */}
          <GlassSurface className="flex flex-wrap items-end gap-3 rounded-2xl px-4 py-3.5">
            <TextField
              label={t.settings.presetName}
              value={form.presetName}
              onChange={(event) => update('presetName', event.target.value)}
              placeholder={t.settings.presetPlaceholder}
              className="w-56"
            />
            <div className="flex flex-wrap items-center gap-2">
              <Button
                variant="secondary"
                size="sm"
                onClick={() => toast.push({ title: t.settings.imported, tone: 'info' })}
              >
                <FolderOpen aria-hidden className="size-4" />
                {t.settings.import}
              </Button>
              <Button
                variant="secondary"
                size="sm"
                onClick={() => toast.push({ title: t.settings.saved, tone: 'success' })}
              >
                <Save aria-hidden className="size-4" />
                {t.settings.saveAs}
              </Button>
              <Button variant="ghost" size="sm" onClick={restoreDefaults}>
                <RotateCcw aria-hidden className="size-4" />
                {t.settings.restoreDefaults}
              </Button>
            </div>
            <span className="text-xs text-ink-muted">{t.app.demoHint}</span>
          </GlassSurface>

          <div className="grid grid-cols-1 gap-5 lg:grid-cols-2 xl:grid-cols-3">
            <SolidSurface className="flex flex-col gap-5 p-5">
              <h2 className="text-[15px] font-semibold text-ink">{t.settings.readingCard}</h2>
              <SliderField
                label={t.settings.readTime}
                value={form.readTimeMs}
                min={settingsLimits.readTimeMs.min}
                max={settingsLimits.readTimeMs.max}
                step={settingsLimits.readTimeMs.step}
                unit={t.settings.msUnit}
                onChange={(value) => update('readTimeMs', value)}
              />
              <StepperField
                label={t.settings.readLedPower}
                value={form.readLedPower}
                onChange={(value) => update('readLedPower', value)}
                hint={t.settings.ledPowerHint[form.readLedPower as 1 | 2 | 3 | 4]}
              />
            </SolidSurface>

            <SolidSurface className="flex flex-col gap-5 p-5">
              <h2 className="text-[15px] font-semibold text-ink">{t.settings.erasingCard}</h2>
              <SliderField
                label={t.settings.eraseTime}
                value={form.eraseTimeMs}
                min={settingsLimits.eraseTimeMs.min}
                max={settingsLimits.eraseTimeMs.max}
                step={settingsLimits.eraseTimeMs.step}
                unit={t.settings.msUnit}
                onChange={(value) => update('eraseTimeMs', value)}
              />
              <StepperField
                label={t.settings.eraseLedPower}
                value={form.eraseLedPower}
                onChange={(value) => update('eraseLedPower', value)}
                hint={t.settings.ledPowerHint[form.eraseLedPower as 1 | 2 | 3 | 4]}
              />
            </SolidSurface>

            <SolidSurface className="flex flex-col gap-5 p-5 lg:col-span-2 xl:col-span-1">
              <h2 className="text-[15px] font-semibold text-ink">{t.settings.pmtCard}</h2>
              <StepperField
                label={t.settings.pmtGain}
                value={form.pmtGain}
                onChange={(value) => update('pmtGain', value)}
                hint={t.settings.pmtGainHint[form.pmtGain as 1 | 2 | 3 | 4]}
              />
              <p className="text-xs text-ink-muted">
                #S1%M{form.mode === 'automatic' ? '1' : '2'}G{form.pmtGain}L
                {String(form.readTimeMs).padStart(5, '0')}P{form.readLedPower}Z
                {String(form.eraseTimeMs).padStart(5, '0')}Q{form.eraseLedPower}&
              </p>
            </SolidSurface>
          </div>
        </div>

        {/* Rodapé fixo de alterações */}
        <div className="pointer-events-none sticky bottom-4 z-20 mt-auto">
          <GlassSurface className="pointer-events-auto flex flex-wrap items-center gap-3 rounded-2xl px-4 py-3">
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
