import { useEffect, useState } from 'react'
import { Button } from '@/components/ui/Button'
import { TextField } from '@/components/ui/Field'
import { Switch } from '@/components/ui/Switch'
import { t } from '@/content/i18n'
import type { Dosimeter, Reader } from '@/types/ui'

type Errors = Record<string, string>

function parseFactor(value: string): number | null {
  const parsed = Number(value.replace(',', '.'))
  return Number.isFinite(parsed) && parsed > 0 ? parsed : null
}

/* --------------------------------- Dosímetro --------------------------------- */

export function DosimeterForm({
  initial,
  onSubmit,
  onCancel,
}: {
  initial: Dosimeter | null
  onSubmit: (value: Dosimeter) => void
  onCancel: () => void
}) {
  const [form, setForm] = useState<Dosimeter>(
    initial ?? { id: '', eccHp10: 1, eccHp007: 1, beginDate: '', endDate: '', active: true },
  )
  const [errors, setErrors] = useState<Errors>({})

  useEffect(() => {
    if (initial) setForm(initial)
  }, [initial])

  function set<K extends keyof Dosimeter>(key: K, value: Dosimeter[K]) {
    setForm((current) => ({ ...current, [key]: value }))
  }

  function submit() {
    const next: Errors = {}
    if (!/^\d{10}$/.test(form.id.trim())) next.id = t.results.form.idHint
    if (parseFactor(String(form.eccHp10)) === null) next.eccHp10 = t.results.form.invalidNumber
    if (parseFactor(String(form.eccHp007)) === null) next.eccHp007 = t.results.form.invalidNumber
    if (!form.beginDate) next.beginDate = t.results.form.required
    if (!form.endDate) next.endDate = t.results.form.required
    if (form.beginDate && form.endDate && form.endDate < form.beginDate) {
      next.endDate = t.results.form.endDateBeforeStart
    }
    setErrors(next)
    if (Object.keys(next).length === 0) {
      onSubmit({
        ...form,
        id: form.id.trim(),
        eccHp10: parseFactor(String(form.eccHp10))!,
        eccHp007: parseFactor(String(form.eccHp007))!,
      })
    }
  }

  return (
    <form
      className="flex flex-col gap-4"
      onSubmit={(event) => {
        event.preventDefault()
        submit()
      }}
    >
      <TextField
        label={t.results.form.dosimeterId}
        required
        value={form.id}
        onChange={(event) => set('id', event.target.value)}
        error={errors.id}
        hint={t.results.form.idHint}
        inputMode="numeric"
        maxLength={10}
        disabled={initial !== null}
        data-autofocus
      />
      <div className="grid grid-cols-2 gap-3">
        <TextField
          label={t.results.form.eccHp10}
          required
          value={String(form.eccHp10)}
          onChange={(event) => set('eccHp10', Number(event.target.value.replace(',', '.')) || 0)}
          error={errors.eccHp10}
          inputMode="decimal"
        />
        <TextField
          label={t.results.form.eccHp007}
          required
          value={String(form.eccHp007)}
          onChange={(event) => set('eccHp007', Number(event.target.value.replace(',', '.')) || 0)}
          error={errors.eccHp007}
          inputMode="decimal"
        />
        <TextField
          label={t.results.form.beginDate}
          required
          type="date"
          value={form.beginDate}
          onChange={(event) => set('beginDate', event.target.value)}
          error={errors.beginDate}
        />
        <TextField
          label={t.results.form.endDate}
          required
          type="date"
          value={form.endDate}
          onChange={(event) => set('endDate', event.target.value)}
          error={errors.endDate}
        />
      </div>
      <label className="flex items-center justify-between gap-3 rounded-xl border border-stroke-subtle bg-solid px-3 py-2.5">
        <span className="text-[13px] font-medium text-ink">{t.results.form.active}</span>
        <Switch checked={form.active} onChange={(value) => set('active', value)} label={t.results.form.active} />
      </label>
      <div className="mt-1 flex items-center justify-end gap-3">
        <Button type="button" variant="ghost" onClick={onCancel}>
          {t.results.cancel}
        </Button>
        <Button type="submit" variant="primary">
          {t.results.save}
        </Button>
      </div>
    </form>
  )
}

/* ---------------------------------- Leitora ---------------------------------- */

export function ReaderForm({
  initial,
  onSubmit,
  onCancel,
}: {
  initial: Reader | null
  onSubmit: (value: Reader) => void
  onCancel: () => void
}) {
  const [form, setForm] = useState<Reader>(
    initial ?? { id: '', rcf: 0.0000168, active: true, beginDate: '', endDate: '' },
  )
  const [errors, setErrors] = useState<Errors>({})

  useEffect(() => {
    if (initial) setForm(initial)
  }, [initial])

  function set<K extends keyof Reader>(key: K, value: Reader[K]) {
    setForm((current) => ({ ...current, [key]: value }))
  }

  function submit() {
    const next: Errors = {}
    if (!form.id.trim()) next.id = t.results.form.required
    if (parseFactor(String(form.rcf)) === null) next.rcf = t.results.form.invalidNumber
    if (!form.beginDate) next.beginDate = t.results.form.required
    if (!form.endDate) next.endDate = t.results.form.required
    if (form.beginDate && form.endDate && form.endDate < form.beginDate) {
      next.endDate = t.results.form.endDateBeforeStart
    }
    setErrors(next)
    if (Object.keys(next).length === 0) {
      onSubmit({ ...form, id: form.id.trim(), rcf: parseFactor(String(form.rcf))! })
    }
  }

  return (
    <form
      className="flex flex-col gap-4"
      onSubmit={(event) => {
        event.preventDefault()
        submit()
      }}
    >
      <TextField
        label={t.results.form.readerId}
        required
        value={form.id}
        onChange={(event) => set('id', event.target.value)}
        error={errors.id}
        disabled={initial !== null}
        data-autofocus
      />
      <TextField
        label={t.results.form.rcf}
        required
        value={String(form.rcf)}
        onChange={(event) => set('rcf', Number(event.target.value.replace(',', '.')) || 0)}
        error={errors.rcf}
        inputMode="decimal"
      />
      <div className="grid grid-cols-2 gap-3">
        <TextField
          label={t.results.form.beginDate}
          required
          type="date"
          value={form.beginDate}
          onChange={(event) => set('beginDate', event.target.value)}
          error={errors.beginDate}
        />
        <TextField
          label={t.results.form.endDate}
          required
          type="date"
          value={form.endDate}
          onChange={(event) => set('endDate', event.target.value)}
          error={errors.endDate}
        />
      </div>
      <label className="flex items-center justify-between gap-3 rounded-xl border border-stroke-subtle bg-solid px-3 py-2.5">
        <span className="text-[13px] font-medium text-ink">{t.results.form.active}</span>
        <Switch checked={form.active} onChange={(value) => set('active', value)} label={t.results.form.active} />
      </label>
      <div className="mt-1 flex items-center justify-end gap-3">
        <Button type="button" variant="ghost" onClick={onCancel}>
          {t.results.cancel}
        </Button>
        <Button type="submit" variant="primary">
          {t.results.save}
        </Button>
      </div>
    </form>
  )
}
