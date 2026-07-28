import { useMemo, useState, type ReactNode } from 'react'
import { ArrowDown, ArrowUp, ArrowUpDown } from 'lucide-react'
import { cn } from '@/lib/utils'

export interface ColumnDef<T> {
  key: string
  header: string
  render?: (row: T) => ReactNode
  sortValue?: (row: T) => string | number
  align?: 'left' | 'right' | 'center'
  className?: string
}

type SortDirection = 'asc' | 'desc'

/**
 * Tabela de dados com cabeçalho fixo, ordenação visual, seleção de linha
 * e rolagem interna. Cabeçalhos semânticos e aria-sort.
 */
export function DataTable<T>({
  columns,
  rows,
  keyExtractor,
  caption,
  emptyState,
  selectedKey,
  onSelectRow,
  initialSort,
  className,
}: {
  columns: ColumnDef<T>[]
  rows: T[]
  keyExtractor: (row: T) => string
  caption: string
  emptyState?: ReactNode
  selectedKey?: string | null
  onSelectRow?: (row: T) => void
  initialSort?: { key: string; direction: SortDirection }
  className?: string
}) {
  const [sort, setSort] = useState<{ key: string; direction: SortDirection } | null>(
    initialSort ?? null,
  )

  const sortedRows = useMemo(() => {
    if (!sort) return rows
    const column = columns.find((c) => c.key === sort.key)
    if (!column?.sortValue) return rows
    const factor = sort.direction === 'asc' ? 1 : -1
    return [...rows].sort((a, b) => {
      const va = column.sortValue!(a)
      const vb = column.sortValue!(b)
      if (typeof va === 'number' && typeof vb === 'number') return (va - vb) * factor
      return String(va).localeCompare(String(vb), 'pt-BR') * factor
    })
  }, [rows, sort, columns])

  function toggleSort(key: string) {
    setSort((current) => {
      if (current?.key !== key) return { key, direction: 'asc' }
      if (current.direction === 'asc') return { key, direction: 'desc' }
      return null
    })
  }

  return (
    <div className={cn('min-h-0 overflow-auto', className)}>
      <table className="w-full border-collapse text-sm">
        <caption className="sr-only">{caption}</caption>
        <thead className="sticky top-0 z-10">
          <tr className="bg-solid-subtle">
            {columns.map((column) => {
              const sorted = sort?.key === column.key
              return (
                <th
                  key={column.key}
                  scope="col"
                  aria-sort={
                    sorted ? (sort.direction === 'asc' ? 'ascending' : 'descending') : undefined
                  }
                  className={cn(
                    'border-b border-stroke-subtle px-2.5 py-2.5 text-xs font-semibold text-ink-muted',
                    column.align === 'right' && 'text-right',
                    column.align === 'center' && 'text-center',
                  )}
                >
                  {column.sortValue ? (
                    <button
                      type="button"
                      onClick={() => toggleSort(column.key)}
                      className={cn(
                        'inline-flex items-center gap-1 rounded-md px-1 py-0.5 transition-colors duration-200 hover:text-ink',
                        sorted && 'text-accent-strong',
                      )}
                    >
                      {column.header}
                      {sorted ? (
                        sort.direction === 'asc' ? (
                          <ArrowUp className="size-3.5" aria-hidden />
                        ) : (
                          <ArrowDown className="size-3.5" aria-hidden />
                        )
                      ) : (
                        <ArrowUpDown className="size-3.5 opacity-50" aria-hidden />
                      )}
                    </button>
                  ) : (
                    column.header
                  )}
                </th>
              )
            })}
          </tr>
        </thead>
        <tbody>
          {sortedRows.map((row) => {
            const key = keyExtractor(row)
            const selected = selectedKey === key
            return (
              <tr
                key={key}
                tabIndex={onSelectRow ? 0 : undefined}
                aria-selected={onSelectRow ? selected : undefined}
                onClick={onSelectRow ? () => onSelectRow(row) : undefined}
                onKeyDown={
                  onSelectRow
                    ? (event) => {
                        if (event.key === 'Enter' || event.key === ' ') {
                          event.preventDefault()
                          onSelectRow(row)
                        }
                      }
                    : undefined
                }
                className={cn(
                  'border-b border-stroke-subtle/70 transition-colors duration-150 last:border-0',
                  onSelectRow && 'cursor-pointer',
                  selected ? 'bg-accent-soft' : 'hover:bg-ink/4',
                )}
              >
                {columns.map((column) => (
                  <td
                    key={column.key}
                    className={cn(
                      'tnum px-2.5 py-2 text-[13px] whitespace-nowrap text-ink',
                      column.align === 'right' && 'text-right',
                      column.align === 'center' && 'text-center',
                      column.className,
                    )}
                  >
                    {column.render ? column.render(row) : null}
                  </td>
                ))}
              </tr>
            )
          })}
        </tbody>
      </table>
      {sortedRows.length === 0 && emptyState ? emptyState : null}
    </div>
  )
}
