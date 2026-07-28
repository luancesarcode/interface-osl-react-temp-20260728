import { useMemo, useState } from 'react'
import { CornerDownLeft, Search } from 'lucide-react'
import { Button } from '@/components/ui/Button'
import { EmptyState } from '@/components/ui/EmptyState'
import { TextField } from '@/components/ui/Field'
import { Sheet } from '@/components/ui/Sheet'
import { t } from '@/content/i18n'
import { protocolCommandFixtures } from '@/mocks/fixtures'

/** Drawer com o protocolo de comunicação e comandos pesquisáveis. */
export function ProtocolDrawer({
  open,
  onClose,
  onInsert,
}: {
  open: boolean
  onClose: () => void
  onInsert: (command: string) => void
}) {
  const [search, setSearch] = useState('')

  const commands = useMemo(() => {
    const availableCommands = protocolCommandFixtures()
    const term = search.trim().toLowerCase()
    if (!term) return availableCommands
    return availableCommands.filter(
      (item) =>
        item.command.toLowerCase().includes(term) ||
        item.description.toLowerCase().includes(term),
    )
  }, [search])

  return (
    <Sheet open={open} onClose={onClose} title={t.maintenance.protocolTitle} subtitle={t.maintenance.frameFormat}>
      <div className="relative mb-3">
        <Search
          aria-hidden
          className="pointer-events-none absolute top-1/2 left-3 size-4 -translate-y-1/2 text-ink-muted"
        />
        <TextField
          aria-label={t.maintenance.protocolSearch}
          placeholder={t.maintenance.protocolSearch}
          value={search}
          onChange={(event) => setSearch(event.target.value)}
          className="pl-9"
          data-autofocus
        />
      </div>

      {commands.length === 0 ? (
        <EmptyState icon={<Search />} title={t.maintenance.protocolEmpty} />
      ) : (
        <ul className="flex flex-col gap-2">
          {commands.map((item) => (
            <li
              key={item.command}
              className="flex items-center gap-3 rounded-xl border border-stroke-subtle bg-solid px-3 py-2.5"
            >
              <div className="min-w-0 flex-1">
                <code className="tnum block truncate font-mono text-[13px] font-semibold text-accent-strong">
                  {item.command}
                </code>
                <p className="text-xs text-ink-muted">{item.description}</p>
              </div>
              <Button
                variant="ghost"
                size="sm"
                onClick={() => {
                  onInsert(item.command)
                  onClose()
                }}
              >
                <CornerDownLeft aria-hidden className="size-4" />
                {t.maintenance.insert}
              </Button>
            </li>
          ))}
        </ul>
      )}
    </Sheet>
  )
}
