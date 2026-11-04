import { useEffect, useMemo, useState } from 'react'
import {
  CreditCard,
  Download,
  Gauge,
  Pencil,
  Plus,
  Radiation,
  Search,
  SearchX,
  Trash2,
  Waves,
} from 'lucide-react'
import { isAdmin, useAppState } from '@/app/store'
import { PageHeader } from '@/components/layout/PageHeader'
import { Badge, ReadingStatusBadge } from '@/components/ui/Badge'
import { Button } from '@/components/ui/Button'
import { DataTable } from '@/components/ui/DataTable'
import { Dialog } from '@/components/ui/Dialog'
import { EmptyState } from '@/components/ui/EmptyState'
import { TextField } from '@/components/ui/Field'
import { SegmentedControl } from '@/components/ui/SegmentedControl'
import { Sheet } from '@/components/ui/Sheet'
import { SolidSurface } from '@/components/ui/Surface'
import { Tooltip } from '@/components/ui/Tooltip'
import { useToast } from '@/components/ui/Toast'
import { t } from '@/content/i18n'
import {
  formatCounts,
  formatDate,
  formatDateTime,
  formatDose,
  formatFactor,
} from '@/lib/format'
import { buildResultsExportPayload } from '@/lib/export'
import {
  fromDosimeter,
  fromReader,
  getBackendClient,
  toBackgroundRecord,
  toDoseRecord,
  toDosimeter,
  toReader,
} from '@/lib/backendClient'
import type { BackgroundRecord, DoseRecord, Dosimeter, Reader, ReadingStatus } from '@/types/ui'
import {
  getBackgroundColumns,
  getDoseColumns,
  getDosimeterColumns,
  getReaderColumns,
} from './datasetColumns'
import { DosimeterForm, ReaderForm } from './RecordForms'

type DatasetKey = 'readings' | 'background' | 'dosimeters' | 'readers'
type QuickFilter = 'all' | 'ready' | 'needErase' | 'active' | 'inactive'
type SheetState =
  | { mode: 'closed' }
  | { mode: 'detail'; id: string }
  | { mode: 'new' }
  | { mode: 'edit'; id: string }

export function ResultsPage() {
  const doseColumns = getDoseColumns()
  const backgroundColumns = getBackgroundColumns()
  const dosimeterColumns = getDosimeterColumns()
  const readerColumns = getReaderColumns()
  const state = useAppState()
  const toast = useToast()
  const backend = getBackendClient()

  const [dataset, setDataset] = useState<DatasetKey>('readings')
  const [search, setSearch] = useState('')
  const [dateFrom, setDateFrom] = useState('')
  const [dateTo, setDateTo] = useState('')
  const [quick, setQuick] = useState<QuickFilter>('all')
  const [selectedId, setSelectedId] = useState<string | null>(null)
  const [sheet, setSheet] = useState<SheetState>({ mode: 'closed' })
  const [deleteTarget, setDeleteTarget] = useState<{ kind: 'dosimeter' | 'reader'; id: string } | null>(null)

  const [doseRecords, setDoseRecords] = useState<DoseRecord[]>([])
  const [backgroundRecords, setBackgroundRecords] = useState<BackgroundRecord[]>([])
  const [dosimeters, setDosimeters] = useState<Dosimeter[]>([])
  const [readers, setReaders] = useState<Reader[]>([])

  const empty = false
  const temporal = dataset === 'readings' || dataset === 'background'
  const manageable = dataset === 'dosimeters' || dataset === 'readers'
  // Cadastro de dosímetros e leitoras é administrativo; o backend também recusa operadores.
  const editable = manageable && isAdmin(state)

  const rows = useMemo(() => {
    const term = search.trim().toLowerCase()
    const inRange = (iso: string) => {
      const day = iso.slice(0, 10)
      if (dateFrom && day < dateFrom) return false
      if (dateTo && day > dateTo) return false
      return true
    }

    function filterTemporal<T extends { dosimeterId: string; time: string; status: ReadingStatus }>(
      source: T[],
    ): T[] {
      return source.filter((row) => {
        if (term && !row.dosimeterId.toLowerCase().includes(term)) return false
        if (!inRange(row.time)) return false
        if (quick === 'ready' && row.status !== 'Ready to Use') return false
        if (quick === 'needErase' && row.status !== 'Need to Erase') return false
        return true
      })
    }
    if (dataset === 'readings') {
      return filterTemporal(empty ? [] : doseRecords)
    }
    if (dataset === 'background') {
      return filterTemporal(empty ? [] : backgroundRecords)
    }
    if (dataset === 'dosimeters') {
      const source = empty ? [] : dosimeters
      return source.filter((row) => {
        if (term && !row.id.toLowerCase().includes(term)) return false
        if (quick === 'active' && !row.active) return false
        if (quick === 'inactive' && row.active) return false
        return true
      })
    }
    const source = empty ? [] : readers
    return source.filter((row) => {
      if (term && !row.id.toLowerCase().includes(term)) return false
      if (quick === 'active' && !row.active) return false
      if (quick === 'inactive' && row.active) return false
      return true
    })
  }, [dataset, search, dateFrom, dateTo, quick, empty, doseRecords, backgroundRecords, dosimeters, readers])

  useEffect(() => {
    if (!backend || !state.backendReady) return
    let cancelled = false
    void Promise.all([
      backend.queryRecords({ dataset: 'readings', limit: 2000 }),
      backend.queryRecords({ dataset: 'background', limit: 2000 }),
      backend.queryRecords({ dataset: 'dosimeters', limit: 2000 }),
      backend.queryRecords({ dataset: 'readers', limit: 2000 }),
    ])
      .then(([readingResult, backgroundResult, dosimeterResult, readerResult]) => {
        if (cancelled) return
        setDoseRecords(readingResult.items.map((item) => toDoseRecord(item)))
        setBackgroundRecords(backgroundResult.items.map((item) => toBackgroundRecord(item)))
        setDosimeters(dosimeterResult.items.map((item) => toDosimeter(item)))
        setReaders(readerResult.items.map((item) => toReader(item)))
      })
      .catch((error: unknown) => {
        if (!cancelled) {
          toast.push({
            title: error instanceof Error ? error.message : String(error),
            tone: 'danger',
          })
        }
      })
    return () => {
      cancelled = true
    }
  }, [backend, state.backendReady, state.recentResults.length])

  const quickOptions = temporal
    ? [
        { value: 'all' as QuickFilter, label: t.results.all },
        { value: 'ready' as QuickFilter, label: t.results.ready },
        { value: 'needErase' as QuickFilter, label: t.results.needErase },
      ]
    : [
        { value: 'all' as QuickFilter, label: t.results.all },
        { value: 'active' as QuickFilter, label: t.results.active },
        { value: 'inactive' as QuickFilter, label: t.results.inactive },
      ]

  function changeDataset(next: DatasetKey) {
    setDataset(next)
    setSearch('')
    setQuick('all')
    setDateFrom('')
    setDateTo('')
    setSelectedId(null)
    setSheet({ mode: 'closed' })
    setDeleteTarget(null)
  }

  function openRow(id: string) {
    setSelectedId(id)
    setSheet({ mode: 'detail', id })
  }

  const selectedDoseRow =
    sheet.mode === 'detail' && dataset === 'readings'
      ? (rows as DoseRecord[]).find((row) => row.id === sheet.id) ?? null
      : null
  const selectedBackgroundRow =
    sheet.mode === 'detail' && dataset === 'background'
      ? (rows as BackgroundRecord[]).find((row) => row.id === sheet.id) ?? null
      : null
  const selectedDosimeter =
    sheet.mode !== 'closed' && sheet.mode !== 'new' && dataset === 'dosimeters'
      ? dosimeters.find((row) => row.id === sheet.id) ?? null
      : null
  const selectedReader =
    sheet.mode !== 'closed' && sheet.mode !== 'new' && dataset === 'readers'
      ? readers.find((row) => row.id === sheet.id) ?? null
      : null

  const exportPayload = useMemo(() => {
    if (dataset === 'readings') {
      return buildResultsExportPayload(dataset, rows as DoseRecord[])
    }
    if (dataset === 'background') {
      return buildResultsExportPayload(dataset, rows as BackgroundRecord[])
    }
    if (dataset === 'dosimeters') {
      return buildResultsExportPayload(dataset, rows as Dosimeter[])
    }
    return buildResultsExportPayload(dataset, rows as Reader[])
  }, [dataset, rows])

  function saveDosimeter(value: Dosimeter) {
    if (sheet.mode === 'new' && dosimeters.some((row) => row.id === value.id)) {
      toast.push({ title: t.results.duplicateDosimeter, tone: 'danger' })
      return
    }
    if (backend) {
      const operation =
        sheet.mode === 'new'
          ? backend.createRecord('dosimeters', fromDosimeter(value))
          : backend.updateRecord('dosimeters', value.id, fromDosimeter(value))
      void operation
        .then((saved) => {
          const normalized = toDosimeter(saved)
          setDosimeters((current) => {
            const exists = current.some((row) => row.id === normalized.id)
            return exists
              ? current.map((row) => (row.id === normalized.id ? normalized : row))
              : [normalized, ...current]
          })
          setSheet({ mode: 'closed' })
          toast.push({ title: t.results.saved, tone: 'success' })
        })
        .catch((error: unknown) =>
          toast.push({
            title: error instanceof Error ? error.message : String(error),
            tone: 'danger',
          }),
        )
      return
    }
    setDosimeters((current) => {
      const exists = current.some((row) => row.id === value.id)
      return exists ? current.map((row) => (row.id === value.id ? value : row)) : [value, ...current]
    })
    setSheet({ mode: 'closed' })
    toast.push({ title: t.results.saved, tone: 'success' })
  }

  function saveReader(value: Reader) {
    if (sheet.mode === 'new' && readers.some((row) => row.id === value.id)) {
      toast.push({ title: t.results.duplicateReader, tone: 'danger' })
      return
    }
    if (backend) {
      const operation =
        sheet.mode === 'new'
          ? backend.createRecord('readers', fromReader(value))
          : backend.updateRecord('readers', value.id, fromReader(value))
      void operation
        .then((saved) => {
          const normalized = toReader(saved)
          setReaders((current) => {
            const exists = current.some((row) => row.id === normalized.id)
            return exists
              ? current.map((row) => (row.id === normalized.id ? normalized : row))
              : [normalized, ...current]
          })
          setSheet({ mode: 'closed' })
          toast.push({ title: t.results.saved, tone: 'success' })
        })
        .catch((error: unknown) =>
          toast.push({
            title: error instanceof Error ? error.message : String(error),
            tone: 'danger',
          }),
        )
      return
    }
    setReaders((current) => {
      const exists = current.some((row) => row.id === value.id)
      return exists ? current.map((row) => (row.id === value.id ? value : row)) : [value, ...current]
    })
    setSheet({ mode: 'closed' })
    toast.push({ title: t.results.saved, tone: 'success' })
  }

  function confirmDelete() {
    if (!deleteTarget) return
    if (backend) {
      const datasetName = deleteTarget.kind === 'dosimeter' ? 'dosimeters' : 'readers'
      void backend
        .deleteRecord(datasetName, deleteTarget.id)
        .then(() => {
          if (deleteTarget.kind === 'dosimeter') {
            setDosimeters((current) => current.filter((row) => row.id !== deleteTarget.id))
          } else {
            setReaders((current) => current.filter((row) => row.id !== deleteTarget.id))
          }
          setDeleteTarget(null)
          setSheet({ mode: 'closed' })
          setSelectedId(null)
          toast.push({ title: t.results.deleted, tone: 'success' })
        })
        .catch((error: unknown) =>
          toast.push({
            title: error instanceof Error ? error.message : String(error),
            tone: 'danger',
          }),
        )
      return
    }
    if (deleteTarget.kind === 'dosimeter') {
      setDosimeters((current) => current.filter((row) => row.id !== deleteTarget.id))
    } else {
      setReaders((current) => current.filter((row) => row.id !== deleteTarget.id))
    }
    setDeleteTarget(null)
    setSheet({ mode: 'closed' })
    setSelectedId(null)
    toast.push({ title: t.results.deleted, tone: 'success' })
  }

  function exportDataset() {
    if (!backend) return
    void backend
      .exportRecords(dataset, 'xlsx', exportPayload)
      .then((result) => {
        if (result.canceled) return
        toast.push({
          title: t.results.exported,
          description: result.path,
          tone: 'success',
        })
      })
      .catch((error: unknown) =>
        toast.push({
          title: error instanceof Error ? error.message : String(error),
          tone: 'danger',
        }),
      )
  }

  return (
    <div className="mx-auto flex max-w-[1500px] flex-col gap-5 p-5 xl:p-6">
      <PageHeader
        title={t.results.title}
        subtitle={t.results.subtitle}
        actions={
          <SegmentedControl<DatasetKey>
            label={t.results.datasetLabel}
            value={dataset}
            onChange={changeDataset}
            options={[
              { value: 'readings', label: t.results.datasets.readings, icon: <Radiation className="size-4" aria-hidden /> },
              { value: 'background', label: t.results.datasets.background, icon: <Waves className="size-4" aria-hidden /> },
              { value: 'dosimeters', label: t.results.datasets.dosimeters, icon: <CreditCard className="size-4" aria-hidden /> },
              { value: 'readers', label: t.results.datasets.readers, icon: <Gauge className="size-4" aria-hidden /> },
            ]}
          />
        }
      />

      <SolidSurface className="flex min-h-[480px] flex-col overflow-hidden">
        {/* Toolbar contextual */}
        <div className="flex flex-wrap items-end gap-3 border-b border-stroke-subtle px-4 py-3">
          <div className="relative w-52">
            <Search
              aria-hidden
              className="pointer-events-none absolute top-1/2 left-3 size-4 -translate-y-1/2 text-ink-muted"
            />
            <TextField
              aria-label={t.results.searchPlaceholder}
              placeholder={t.results.searchPlaceholder}
              value={search}
              onChange={(event) => setSearch(event.target.value)}
              className="h-9 pl-9"
            />
          </div>

          {temporal ? (
            <div className="flex items-end gap-2" role="group" aria-label={t.results.dateFilter}>
              <TextField
                label={t.results.dateFrom}
                type="date"
                value={dateFrom}
                max={dateTo || undefined}
                onChange={(event) => setDateFrom(event.target.value)}
                className="h-9 w-40"
              />
              <TextField
                label={t.results.dateTo}
                type="date"
                value={dateTo}
                min={dateFrom || undefined}
                onChange={(event) => setDateTo(event.target.value)}
                className="h-9 w-40"
              />
            </div>
          ) : null}

          <SegmentedControl<QuickFilter>
            label={t.results.quickFilters}
            value={quick}
            onChange={setQuick}
            options={quickOptions}
            size="sm"
          />

          <div className="ml-auto flex items-center gap-2">
            <Badge tone="neutral" className="tnum">
              {t.results.rowCount(rows.length)}
            </Badge>
            <Tooltip content={backend ? t.results.export : t.results.exportDisabled}>
              <span tabIndex={0}>
                <Button variant="secondary" size="sm" disabled={!backend} onClick={exportDataset}>
                  <Download aria-hidden className="size-4" />
                  {t.results.export}
                </Button>
              </span>
            </Tooltip>
            {editable ? (
              <Button variant="primary" size="sm" onClick={() => setSheet({ mode: 'new' })}>
                <Plus aria-hidden className="size-4" />
                {dataset === 'dosimeters' ? t.results.newDosimeter : t.results.newReader}
              </Button>
            ) : null}
          </div>
        </div>

        {/* Tabela única do conjunto selecionado */}
        {dataset === 'readings' ? (
          <DataTable
            key={dataset}
            columns={doseColumns}
            rows={rows as DoseRecord[]}
            keyExtractor={(row) => row.id}
            caption={t.results.datasets.readings}
            selectedKey={selectedId}
            onSelectRow={(row) => openRow(row.id)}
            initialSort={{ key: 'time', direction: 'desc' }}
            className="max-h-[520px]"
            emptyState={
              <EmptyState
                icon={<SearchX />}
                title={empty ? t.results.emptyDataset : t.results.empty}
                description={empty ? t.results.emptyDatasetHint : t.results.emptyHint}
              />
            }
          />
        ) : dataset === 'background' ? (
          <DataTable
            key={dataset}
            columns={backgroundColumns}
            rows={rows as BackgroundRecord[]}
            keyExtractor={(row) => row.id}
            caption={t.results.datasets.background}
            selectedKey={selectedId}
            onSelectRow={(row) => openRow(row.id)}
            initialSort={{ key: 'time', direction: 'desc' }}
            className="max-h-[520px]"
            emptyState={
              <EmptyState
                icon={<SearchX />}
                title={empty ? t.results.emptyDataset : t.results.empty}
                description={empty ? t.results.emptyDatasetHint : t.results.emptyHint}
              />
            }
          />
        ) : dataset === 'dosimeters' ? (
          <DataTable
            columns={dosimeterColumns}
            rows={rows as Dosimeter[]}
            keyExtractor={(row) => row.id}
            caption={t.results.datasets.dosimeters}
            selectedKey={selectedId}
            onSelectRow={(row) => openRow(row.id)}
            className="max-h-[520px]"
            emptyState={
              <EmptyState
                icon={<SearchX />}
                title={empty ? t.results.emptyDataset : t.results.empty}
                description={empty ? t.results.emptyDatasetHint : t.results.emptyHint}
              />
            }
          />
        ) : (
          <DataTable
            columns={readerColumns}
            rows={rows as Reader[]}
            keyExtractor={(row) => row.id}
            caption={t.results.datasets.readers}
            selectedKey={selectedId}
            onSelectRow={(row) => openRow(row.id)}
            className="max-h-[520px]"
            emptyState={
              <EmptyState
                icon={<SearchX />}
                title={empty ? t.results.emptyDataset : t.results.empty}
                description={empty ? t.results.emptyDatasetHint : t.results.emptyHint}
              />
            }
          />
        )}
      </SolidSurface>

      {/* Painel lateral: detalhes / novo / editar */}
      <Sheet
        open={sheet.mode !== 'closed'}
        onClose={() => setSheet({ mode: 'closed' })}
        title={
          sheet.mode === 'new'
            ? dataset === 'dosimeters'
              ? t.results.newDosimeter
              : t.results.newReader
            : sheet.mode === 'edit'
              ? t.results.edit
              : t.results.details
        }
        subtitle={manageable ? undefined : t.results.datasets[dataset]}
        footer={
          sheet.mode === 'detail' && editable ? (
            <>
              <Button
                variant="danger-ghost"
                onClick={() =>
                  setDeleteTarget({
                    kind: dataset === 'dosimeters' ? 'dosimeter' : 'reader',
                    id: (sheet as { mode: 'detail'; id: string }).id,
                  })
                }
              >
                <Trash2 aria-hidden className="size-4" />
                {t.results.delete}
              </Button>
              <Button
                variant="primary"
                onClick={() => setSheet({ mode: 'edit', id: (sheet as { mode: 'detail'; id: string }).id })}
              >
                <Pencil aria-hidden className="size-4" />
                {t.results.edit}
              </Button>
            </>
          ) : undefined
        }
      >
        {sheet.mode === 'detail' && selectedDoseRow ? (
          <dl className="flex flex-col gap-3">
            <DetailRow label={t.results.columns.time} value={formatDateTime(selectedDoseRow.time)} />
            <DetailRow label={t.results.columns.dosimeter} value={selectedDoseRow.dosimeterId} />
            <DetailRow label={t.results.columns.reader} value={selectedDoseRow.readerId} />
            <DetailRow
              label={t.results.columns.hp10Msv}
              value={`${formatDose(selectedDoseRow.hp10Msv)} mSv`}
            />
            <DetailRow
              label={t.results.columns.hp007Msv}
              value={`${formatDose(selectedDoseRow.hp007Msv)} mSv`}
            />
            <DetailRow
              label={t.results.columns.hp10Counts}
              value={formatCounts(selectedDoseRow.hp10Counts)}
            />
            <DetailRow
              label={t.results.columns.hp007Counts}
              value={formatCounts(selectedDoseRow.hp007Counts)}
            />
            <DetailRow
              label={t.results.columns.baselineHp10Counts}
              value={formatCounts(selectedDoseRow.baselineHp10Counts)}
            />
            <DetailRow
              label={t.results.columns.baselineHp007Counts}
              value={formatCounts(selectedDoseRow.baselineHp007Counts)}
            />
            <DetailRow label={t.results.columns.eccHp10} value={formatFactor(selectedDoseRow.eccHp10)} />
            <DetailRow label={t.results.columns.eccHp007} value={formatFactor(selectedDoseRow.eccHp007)} />
            <DetailRow
              label={t.results.columns.rcf}
              value={selectedDoseRow.readerRcf.toExponential(3).replace('.', ',')}
            />
            <div className="flex items-center justify-between gap-3 border-b border-stroke-subtle pb-3">
              <dt className="text-[13px] text-ink-muted">{t.results.columns.status}</dt>
              <dd>
                <ReadingStatusBadge status={selectedDoseRow.status} />
              </dd>
            </div>
          </dl>
        ) : null}

        {sheet.mode === 'detail' && selectedBackgroundRow ? (
          <dl className="flex flex-col gap-3">
            <DetailRow label={t.results.columns.time} value={formatDateTime(selectedBackgroundRow.time)} />
            <DetailRow label={t.results.columns.dosimeter} value={selectedBackgroundRow.dosimeterId} />
            <DetailRow label={t.results.columns.reader} value={selectedBackgroundRow.readerId} />
            <DetailRow
              label={t.results.columns.hp10Counts}
              value={formatCounts(selectedBackgroundRow.hp10Counts)}
            />
            <DetailRow
              label={t.results.columns.hp007Counts}
              value={formatCounts(selectedBackgroundRow.hp007Counts)}
            />
            <div className="flex items-center justify-between gap-3 border-b border-stroke-subtle pb-3">
              <dt className="text-[13px] text-ink-muted">{t.results.columns.status}</dt>
              <dd>
                <ReadingStatusBadge status={selectedBackgroundRow.status} />
              </dd>
            </div>
          </dl>
        ) : null}

        {sheet.mode === 'detail' && selectedDosimeter ? (
          <dl className="flex flex-col gap-3">
            <DetailRow label={t.results.columns.id} value={selectedDosimeter.id} />
            <DetailRow label={t.results.columns.eccHp10} value={formatFactor(selectedDosimeter.eccHp10)} />
            <DetailRow label={t.results.columns.eccHp007} value={formatFactor(selectedDosimeter.eccHp007)} />
            <DetailRow label={t.results.columns.beginDate} value={formatDate(selectedDosimeter.beginDate)} />
            <DetailRow label={t.results.columns.endDate} value={formatDate(selectedDosimeter.endDate)} />
            <div className="flex items-center justify-between gap-3 border-b border-stroke-subtle pb-3">
              <dt className="text-[13px] text-ink-muted">{t.results.columns.status}</dt>
              <dd>
                {selectedDosimeter.active ? (
                  <Badge tone="success">{t.results.activeOne}</Badge>
                ) : (
                  <Badge tone="neutral">{t.results.inactiveOne}</Badge>
                )}
              </dd>
            </div>
          </dl>
        ) : null}

        {sheet.mode === 'detail' && selectedReader ? (
          <dl className="flex flex-col gap-3">
            <DetailRow label={t.results.columns.id} value={selectedReader.id} />
            <DetailRow label={t.results.columns.rcf} value={selectedReader.rcf.toExponential(3).replace('.', ',')} />
            <div className="flex items-center justify-between gap-3 border-b border-stroke-subtle pb-3">
              <dt className="text-[13px] text-ink-muted">{t.results.columns.active}</dt>
              <dd>
                {selectedReader.active ? (
                  <Badge tone="success">{t.results.form.yes}</Badge>
                ) : (
                  <Badge tone="neutral">{t.results.form.no}</Badge>
                )}
              </dd>
            </div>
            <DetailRow label={t.results.columns.beginDate} value={formatDate(selectedReader.beginDate)} />
            <DetailRow label={t.results.columns.endDate} value={formatDate(selectedReader.endDate)} />
          </dl>
        ) : null}

        {sheet.mode === 'new' || sheet.mode === 'edit' ? (
          dataset === 'dosimeters' ? (
            <DosimeterForm
              initial={sheet.mode === 'edit' ? selectedDosimeter : null}
              onSubmit={saveDosimeter}
              onCancel={() => setSheet({ mode: 'closed' })}
            />
          ) : (
            <ReaderForm
              initial={sheet.mode === 'edit' ? selectedReader : null}
              onSubmit={saveReader}
              onCancel={() => setSheet({ mode: 'closed' })}
            />
          )
        ) : null}
      </Sheet>

      {/* Confirmação de exclusão */}
      <Dialog
        open={deleteTarget !== null}
        onClose={() => setDeleteTarget(null)}
        title={t.results.confirmDeleteTitle}
        icon={<Trash2 aria-hidden />}
        footer={
          <>
            <Button variant="ghost" onClick={() => setDeleteTarget(null)}>
              {t.results.cancel}
            </Button>
            <Button variant="danger" onClick={confirmDelete} data-autofocus>
              <Trash2 aria-hidden className="size-4" />
              {t.results.delete}
            </Button>
          </>
        }
      >
        <p className="text-sm text-ink">{t.results.confirmDeleteMessage}</p>
        {deleteTarget ? (
          <p className="tnum mt-2 rounded-xl bg-solid-subtle px-3 py-2 text-sm font-semibold text-ink">
            {t.results.columns.id}: {deleteTarget.id}
          </p>
        ) : null}
        <p className="mt-2 text-xs text-ink-muted">{t.results.confirmDeleteHint}</p>
      </Dialog>
    </div>
  )
}

function DetailRow({ label, value }: { label: string; value: string }) {
  return (
    <div className="flex items-center justify-between gap-3 border-b border-stroke-subtle pb-3">
      <dt className="text-[13px] text-ink-muted">{label}</dt>
      <dd className="tnum text-sm font-semibold text-ink">{value}</dd>
    </div>
  )
}
