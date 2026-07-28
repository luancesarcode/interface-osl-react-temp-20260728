import { Badge, ReadingStatusBadge } from '@/components/ui/Badge'
import { t } from '@/content/i18n'
import type { ColumnDef } from '@/components/ui/DataTable'
import { formatCounts, formatDate, formatDateTime, formatDose, formatFactor } from '@/lib/format'
import type { BackgroundRecord, DoseRecord, Dosimeter, Reader } from '@/types/ui'

export function getDoseColumns(): ColumnDef<DoseRecord>[] {
  return [
    {
    key: 'time',
    header: t.results.columns.time,
    sortValue: (row) => row.time,
    render: (row) => formatDateTime(row.time),
  },
  {
    key: 'dosimeter',
    header: t.results.columns.dosimeter,
    sortValue: (row) => row.dosimeterId,
    render: (row) => <span className="font-medium">{row.dosimeterId}</span>,
  },
  {
    key: 'hp10Msv',
    header: t.results.columns.hp10Msv,
    align: 'right',
    sortValue: (row) => row.hp10Msv,
    render: (row) => formatDose(row.hp10Msv),
  },
  {
    key: 'hp007Msv',
    header: t.results.columns.hp007Msv,
    align: 'right',
    sortValue: (row) => row.hp007Msv,
    render: (row) => formatDose(row.hp007Msv),
  },
  {
    key: 'hp10Counts',
    header: t.results.columns.hp10Counts,
    align: 'right',
    sortValue: (row) => row.hp10Counts,
    render: (row) => formatCounts(row.hp10Counts),
  },
  {
    key: 'hp007Counts',
    header: t.results.columns.hp007Counts,
    align: 'right',
    sortValue: (row) => row.hp007Counts,
    render: (row) => formatCounts(row.hp007Counts),
  },
  {
    key: 'status',
    header: t.results.columns.status,
    sortValue: (row) => row.status,
    render: (row) => <ReadingStatusBadge status={row.status} />,
    },
  ]
}

export function getBackgroundColumns(): ColumnDef<BackgroundRecord>[] {
  return [
    {
    key: 'time',
    header: t.results.columns.time,
    sortValue: (row) => row.time,
    render: (row) => formatDateTime(row.time),
  },
  {
    key: 'dosimeter',
    header: t.results.columns.dosimeter,
    sortValue: (row) => row.dosimeterId,
    render: (row) => <span className="font-medium">{row.dosimeterId}</span>,
  },
  {
    key: 'hp10Counts',
    header: t.results.columns.hp10Counts,
    align: 'right',
    sortValue: (row) => row.hp10Counts,
    render: (row) => formatCounts(row.hp10Counts),
  },
  {
    key: 'hp007Counts',
    header: t.results.columns.hp007Counts,
    align: 'right',
    sortValue: (row) => row.hp007Counts,
    render: (row) => formatCounts(row.hp007Counts),
  },
  {
    key: 'status',
    header: t.results.columns.status,
    sortValue: (row) => row.status,
    render: (row) => <ReadingStatusBadge status={row.status} />,
    },
  ]
}

export function getDosimeterColumns(): ColumnDef<Dosimeter>[] {
  return [
    {
    key: 'id',
    header: t.results.columns.id,
    sortValue: (row) => row.id,
    render: (row) => <span className="font-medium">{row.id}</span>,
  },
  {
    key: 'eccHp10',
    header: t.results.columns.eccHp10,
    align: 'right',
    sortValue: (row) => row.eccHp10,
    render: (row) => formatFactor(row.eccHp10),
  },
  {
    key: 'eccHp007',
    header: t.results.columns.eccHp007,
    align: 'right',
    sortValue: (row) => row.eccHp007,
    render: (row) => formatFactor(row.eccHp007),
  },
  {
    key: 'beginDate',
    header: t.results.columns.beginDate,
    sortValue: (row) => row.beginDate,
    render: (row) => formatDate(row.beginDate),
  },
  {
    key: 'endDate',
    header: t.results.columns.endDate,
    sortValue: (row) => row.endDate,
    render: (row) => formatDate(row.endDate),
  },
  {
    key: 'active',
    header: t.results.columns.status,
    sortValue: (row) => String(row.active),
    render: (row) =>
      row.active ? (
        <Badge tone="success">{t.results.activeOne}</Badge>
      ) : (
        <Badge tone="neutral">{t.results.inactiveOne}</Badge>
      ),
    },
  ]
}

export function getReaderColumns(): ColumnDef<Reader>[] {
  return [
    {
    key: 'id',
    header: t.results.columns.id,
    sortValue: (row) => row.id,
    render: (row) => <span className="font-medium">{row.id}</span>,
  },
  {
    key: 'rcf',
    header: t.results.columns.rcf,
    align: 'right',
    sortValue: (row) => row.rcf,
    render: (row) => row.rcf.toExponential(3).replace('.', ','),
  },
  {
    key: 'active',
    header: t.results.columns.active,
    sortValue: (row) => String(row.active),
    render: (row) =>
      row.active ? (
        <Badge tone="success">{t.results.form.yes}</Badge>
      ) : (
        <Badge tone="neutral">{t.results.form.no}</Badge>
      ),
  },
  {
    key: 'beginDate',
    header: t.results.columns.beginDate,
    sortValue: (row) => row.beginDate,
    render: (row) => formatDate(row.beginDate),
  },
  {
    key: 'endDate',
    header: t.results.columns.endDate,
    sortValue: (row) => row.endDate,
    render: (row) => formatDate(row.endDate),
    },
  ]
}
