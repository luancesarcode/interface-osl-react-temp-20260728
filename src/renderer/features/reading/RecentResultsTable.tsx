import { useMemo, useState } from 'react'
import { Eraser, FileText, Search, SearchX } from 'lucide-react'
import { useAppDispatch, useAppState } from '@/app/store'
import { ReadingStatusBadge } from '@/components/ui/Badge'
import { Button, IconButton } from '@/components/ui/Button'
import { DataTable, type ColumnDef } from '@/components/ui/DataTable'
import { EmptyState } from '@/components/ui/EmptyState'
import { SolidSurface } from '@/components/ui/Surface'
import { TextField } from '@/components/ui/Field'
import { Tooltip } from '@/components/ui/Tooltip'
import { useToast } from '@/components/ui/Toast'
import { t } from '@/content/i18n'
import { getBackendClient } from '@/lib/backendClient'
import { buildRecentReportExport } from '@/lib/export'
import { formatDateTime, formatDose } from '@/lib/format'
import type { DoseRecord } from '@/types/ui'

function recentColumns(): ColumnDef<DoseRecord>[] {
  return [
    {
    key: 'time',
    header: t.reading.table.time,
    sortValue: (row) => row.time,
    render: (row) => formatDateTime(row.time),
  },
  {
    key: 'dosimeter',
    header: t.reading.table.dosimeter,
    sortValue: (row) => row.dosimeterId,
    render: (row) => <span className="font-medium">{row.dosimeterId}</span>,
  },
  {
    key: 'hp10Msv',
    header: t.reading.table.hp10,
    align: 'right',
    sortValue: (row) => row.hp10Msv,
    render: (row) => formatDose(row.hp10Msv),
  },
  {
    key: 'hp007Msv',
    header: t.reading.table.hp007,
    align: 'right',
    sortValue: (row) => row.hp007Msv,
    render: (row) => formatDose(row.hp007Msv),
  },
  {
    key: 'status',
    header: t.reading.table.status,
    sortValue: (row) => row.status,
    render: (row) => <ReadingStatusBadge status={row.status} />,
    },
  ]
}

export function RecentResultsTable() {
  const state = useAppState()
  const dispatch = useAppDispatch()
  const toast = useToast()
  const backend = getBackendClient()
  const [search, setSearch] = useState('')
  const [reporting, setReporting] = useState(false)

  const filtered = useMemo(() => {
    const term = search.trim().toLowerCase()
    if (!term) return state.recentResults
    return state.recentResults.filter((row) => row.dosimeterId.toLowerCase().includes(term))
  }, [state.recentResults, search])

  const hasAny = state.recentResults.length > 0
  const hasFiltered = filtered.length > 0

  async function generateReport() {
    if (!backend || !hasFiltered || reporting) return
    setReporting(true)
    try {
      const result = await backend.exportRecords('readings', 'pdf', buildRecentReportExport(filtered))
      if (result.canceled) return
      toast.push({
        title: t.reading.reportGenerated,
        description: result.path,
        tone: 'success',
      })
    } catch (error) {
      toast.push({
        title: t.reading.reportFailed,
        description: error instanceof Error ? error.message : String(error),
        tone: 'danger',
      })
    } finally {
      setReporting(false)
    }
  }

  return (
    <SolidSurface className="flex min-h-0 flex-col overflow-visible">
      <div className="flex flex-wrap items-center gap-2.5 border-b border-stroke-subtle px-4 py-3">
        <h2 className="mr-auto text-[15px] font-semibold text-ink">{t.reading.recentResults}</h2>
        <div className="relative w-44">
          <Search
            aria-hidden
            className="pointer-events-none absolute top-1/2 left-3 size-4 -translate-y-1/2 text-ink-muted"
          />
          <TextField
            aria-label={t.reading.searchPlaceholder}
            placeholder={t.reading.searchPlaceholder}
            value={search}
            onChange={(event) => setSearch(event.target.value)}
            className="h-9 pl-9"
          />
        </div>
        <Tooltip content={t.reading.clearTable}>
          <IconButton
            label={t.reading.clearTable}
            disabled={!hasAny}
            onClick={() => {
              dispatch({ type: 'CLEAR_RECENT' })
              toast.push({ title: t.reading.clearTableDone, tone: 'info' })
            }}
          >
            <Eraser aria-hidden />
          </IconButton>
        </Tooltip>
        <Tooltip content={t.reading.report}>
          <span>
            <Button
              variant="secondary"
              size="sm"
              disabled={!backend || !hasFiltered}
              loading={reporting}
              onClick={() => void generateReport()}
            >
              <FileText aria-hidden className="size-4" />
              {t.reading.report}
            </Button>
          </span>
        </Tooltip>
      </div>

      <DataTable
        columns={recentColumns()}
        rows={filtered}
        keyExtractor={(row) => row.id}
        caption={t.reading.recentResultsCaption}
        initialSort={{ key: 'time', direction: 'desc' }}
        className="max-h-[420px]"
        emptyState={
          hasAny ? (
            <EmptyState
              icon={<SearchX />}
              title={t.results.empty}
              description={t.results.emptyHint}
            />
          ) : (
            <EmptyState
              icon={<FileText />}
              title={t.results.emptyDataset}
              description={t.results.emptyDatasetHint}
            />
          )
        }
      />
    </SolidSurface>
  )
}
