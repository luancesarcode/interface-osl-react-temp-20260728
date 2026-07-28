import { useEffect, useMemo, useRef, useState } from 'react'
import {
  AlertTriangle,
  ArrowDownLeft,
  ArrowUpRight,
  BookOpenText,
  Cable,
  Copy,
  Eraser,
  FileDown,
  Play,
  Send,
  Square,
  TerminalSquare,
  Unplug,
  XCircle,
} from 'lucide-react'
import { ConnectionBadge } from '@/components/domain/ConnectionBadge'
import { useAppDispatch, useAppState } from '@/app/store'
import { PageHeader } from '@/components/layout/PageHeader'
import { Button } from '@/components/ui/Button'
import { Dialog } from '@/components/ui/Dialog'
import { TextField } from '@/components/ui/Field'
import { Select } from '@/components/ui/Select'
import { GlassSurface } from '@/components/ui/Surface'
import { Tooltip } from '@/components/ui/Tooltip'
import { useToast } from '@/components/ui/Toast'
import { LockedGate } from '@/features/auth/LockedGate'
import { t } from '@/content/i18n'
import { formatNumber, formatTime } from '@/lib/format'
import { cn } from '@/lib/utils'
import { getBackendClient } from '@/lib/backendClient'
import {
  baudRateFixtures,
  consoleLogFixtures,
  interpretFrame,
  portFixtures,
  simulatedReply,
} from '@/mocks/fixtures'
import type { ConnectionStatus, ConsoleLine, ConsoleLineType } from '@/types/ui'
import { ProtocolDrawer } from './ProtocolDrawer'

type ConsoleFilter = 'all' | ConsoleLineType

let lineId = 100

export function MaintenancePage() {
  const filterConfig: { value: ConsoleFilter; label: string }[] = [
    { value: 'all', label: t.maintenance.filters.all },
    { value: 'rx', label: t.maintenance.filters.rx },
    { value: 'tx', label: t.maintenance.filters.tx },
    { value: 'warn', label: t.maintenance.filters.warn },
    { value: 'error', label: t.maintenance.filters.error },
  ]
  const lineConfig: Record<
    ConsoleLineType,
    { label: string; icon: typeof ArrowDownLeft; classes: string }
  > = {
    rx: { label: t.maintenance.rxLabel, icon: ArrowDownLeft, classes: 'text-console-rx' },
    tx: { label: t.maintenance.txLabel, icon: ArrowUpRight, classes: 'text-console-tx' },
    warn: { label: t.maintenance.warnLabel, icon: AlertTriangle, classes: 'text-console-warn' },
    error: { label: t.maintenance.errorLabel, icon: XCircle, classes: 'text-console-error' },
  }
  const toast = useToast()
  const appState = useAppState()
  const dispatch = useAppDispatch()
  const backend = getBackendClient()
  const [port, setPort] = useState('COM54')
  const [ports, setPorts] = useState(portFixtures)
  const [baud, setBaud] = useState('115200')
  const [visualConnection, setVisualConnection] = useState<ConnectionStatus>('disconnected')
  const connection = backend ? appState.connection : visualConnection
  const [lines, setLines] = useState<ConsoleLine[]>([])
  const [filter, setFilter] = useState<ConsoleFilter>('all')
  const [command, setCommand] = useState('')
  const [drawerOpen, setDrawerOpen] = useState(false)
  const [stopConfirm, setStopConfirm] = useState(false)
  const scrollRef = useRef<HTMLDivElement>(null)
  const timers = useRef<number[]>([])

  useEffect(() => {
    return () => timers.current.forEach((timer) => window.clearTimeout(timer))
  }, [])

  useEffect(() => {
    if (!backend) return
    void backend.listPorts().then((result) => {
      const detected = result.items.map((item) => item.device)
      if (detected.length) {
        setPorts(detected)
        setPort(detected[0])
      }
    })
    return backend.onEvent((event) => {
      if (event.name !== 'console.line') return
      const data = event.data
      const type = String(data.type) as ConsoleLineType
      setLines((current) => [
        ...current.slice(-999),
        {
          id: `m-${lineId++}`,
          time: String(data.time ?? formatTime()),
          type,
          raw: String(data.raw ?? ''),
          meaning: typeof data.meaning === 'string' ? data.meaning : undefined,
        },
      ])
    })
  }, [backend])

  const visibleLines = useMemo(
    () => (filter === 'all' ? lines : lines.filter((line) => line.type === filter)),
    [lines, filter],
  )

  useEffect(() => {
    const el = scrollRef.current
    if (el) el.scrollTop = el.scrollHeight
  }, [visibleLines.length])

  function schedule(fn: () => void, delay: number) {
    timers.current.push(window.setTimeout(fn, delay))
  }

  function pushLine(type: ConsoleLineType, raw: string, meaning?: string) {
    setLines((current) => [
      ...current,
      { id: `m-${lineId++}`, time: formatTime(), type, raw, meaning: meaning ?? interpretFrame(raw) },
    ])
  }

  function connect() {
    if (backend) {
      dispatch({ type: 'CONNECT', port, baud: Number(baud) })
      return
    }
    setVisualConnection('connecting')
    schedule(() => {
      setVisualConnection('connected')
      setLines(consoleLogFixtures())
      pushLine(
        'tx',
        '#S1%M1G3L03000P4Z05000Q4&',
        t.maintenance.meanings.configureParametersDetail,
      )
    }, 1100)
  }

  function disconnect() {
    timers.current.forEach((timer) => window.clearTimeout(timer))
    timers.current = []
    if (backend) {
      dispatch({ type: 'DISCONNECT' })
    } else {
      setVisualConnection('disconnected')
    }
  }

  function send(text?: string) {
    const value = (text ?? command).trim()
    if (!value || connection !== 'connected') return
    if (backend) {
      setCommand('')
      void backend.sendRaw(value).catch((error: unknown) => {
        pushLine('error', error instanceof Error ? error.message : String(error))
      })
      return
    }
    pushLine('tx', value)
    setCommand('')
    schedule(() => {
      const reply = simulatedReply(value)
      pushLine(reply.type, reply.raw)
    }, 600)
  }

  function startProcess() {
    send('#S1%C0001&')
    if (backend) return
    schedule(() => pushLine('rx', '#L1%I0000001&'), 1400)
  }

  function stopProcess() {
    if (backend) {
      void backend.sendRaw('#S1%C0010&')
      setStopConfirm(false)
      return
    }
    pushLine('tx', '#S1%C0010&')
    schedule(() => pushLine('rx', '#L1%I0001101&'), 700)
    setStopConfirm(false)
  }

  async function copyLog() {
    const text = visibleLines
      .map((line) => `${line.time} | ${line.type.toUpperCase()} | ${line.raw} | ${line.meaning ?? ''}`)
      .join('\n')
    try {
      if (!navigator.clipboard) throw new Error('Clipboard indisponível')
      await navigator.clipboard.writeText(text)
      toast.push({ title: t.maintenance.copied, tone: 'success' })
    } catch {
      toast.push({ title: t.maintenance.copyFailed, tone: 'danger' })
    }
  }

  return (
    <div className="mx-auto flex max-w-[1500px] flex-col gap-5 p-5 xl:p-6">
      <PageHeader
        title={t.maintenance.title}
        subtitle={t.maintenance.subtitle}
        actions={<ConnectionBadge status={connection} />}
      />

      <LockedGate area="maintenance">
        <div className="flex flex-col gap-4">
          {/* Faixa de conexão */}
          <GlassSurface className="flex flex-wrap items-end gap-3 rounded-2xl px-4 py-3.5">
            <Select
              label={t.maintenance.port}
              value={port}
              onChange={(event) => setPort(event.target.value)}
              options={(appState.backendMode === 'demo' ? ['SIMULADOR_INTERNO'] : ports).map((p) => ({ value: p, label: p }))}
              disabled={connection !== 'disconnected'}
              className="w-32"
            />
            <Select
              label={t.maintenance.baudRate}
              value={baud}
              onChange={(event) => setBaud(event.target.value)}
              options={baudRateFixtures.map((b) => ({ value: String(b), label: formatNumber(b) }))}
              disabled={connection !== 'disconnected'}
              className="w-36"
            />
            {connection === 'connected' ? (
              <Button variant="secondary" onClick={disconnect} className="mb-px">
                <Unplug aria-hidden className="size-4" />
                {t.connection.disconnect}
              </Button>
            ) : (
              <Button
                variant="secondary"
                loading={connection === 'connecting'}
                onClick={connect}
                className="mb-px"
              >
                <Cable aria-hidden className="size-4" />
                {t.connection.connect}
              </Button>
            )}

            <div className="ml-auto flex items-center gap-2">
              <Button
                variant="secondary"
                disabled={connection !== 'connected'}
                onClick={startProcess}
              >
                <Play aria-hidden className="size-4" />
                {t.maintenance.start}
              </Button>
              <Button
                variant="danger"
                disabled={connection !== 'connected'}
                onClick={() => setStopConfirm(true)}
              >
                <Square aria-hidden className="size-4" />
                {t.maintenance.stop}
              </Button>
              <Button variant="ghost" onClick={() => setDrawerOpen(true)}>
                <BookOpenText aria-hidden className="size-4" />
                {t.maintenance.protocol}
              </Button>
            </div>
          </GlassSurface>

          {/* Console técnico escuro */}
          <div className="overflow-hidden rounded-2xl border border-(--console-border) bg-console-bg shadow-(--shadow-lift)">
            <div className="flex flex-wrap items-center gap-2 border-b border-(--console-border) px-4 py-2.5">
              <span className="mr-1 flex items-center gap-2 text-[13px] font-semibold text-console-text">
                <TerminalSquare className="size-4" aria-hidden />
                {t.maintenance.consoleLabel}
              </span>
              <div
                className="ml-auto flex flex-wrap items-center gap-1.5"
                role="group"
                aria-label={t.maintenance.filtersLabel}
              >
                {filterConfig.map((item) => (
                  <button
                    key={item.value}
                    onClick={() => setFilter(item.value)}
                    aria-pressed={filter === item.value}
                    className={cn(
                      'h-7 rounded-full px-3 text-xs font-medium transition-colors duration-200',
                      filter === item.value
                        ? 'bg-white/15 text-white'
                        : 'text-white/55 hover:bg-white/8 hover:text-white/85',
                    )}
                  >
                    {item.label}
                  </button>
                ))}
              </div>
            </div>

            <div
              ref={scrollRef}
              role="log"
              aria-label={t.maintenance.consoleLabel}
              className="h-[340px] overflow-y-auto px-4 py-3 font-mono text-[12.5px] leading-relaxed"
            >
              {visibleLines.length === 0 ? (
                <div className="flex h-full items-center justify-center">
                  <p className="max-w-xs text-center text-white/45">
                    {t.maintenance.consoleEmpty}
                    <span className="block text-xs">{t.maintenance.consoleEmptyHint}</span>
                  </p>
                </div>
              ) : (
                <ul className="flex flex-col gap-1">
                  {visibleLines.map((line) => {
                    const config = lineConfig[line.type]
                    const Icon = config.icon
                    return (
                      <li key={line.id} className="flex items-baseline gap-2.5">
                        <span className="tnum shrink-0 text-white/40">{line.time}</span>
                        <span
                          className={cn(
                            'inline-flex w-16 shrink-0 items-center gap-1 text-[11px] font-bold tracking-wide uppercase',
                            config.classes,
                          )}
                        >
                          <Icon className="size-3.5" aria-hidden />
                          {line.type === 'rx'
                            ? 'RX'
                            : line.type === 'tx'
                              ? 'TX'
                              : line.type === 'warn'
                                ? t.maintenance.warnLabel
                                : t.maintenance.errorLabel}
                        </span>
                        <span className="min-w-0 flex-1 text-console-text">
                          <span className="font-semibold">{line.raw}</span>
                          {line.meaning ? (
                            <span className="text-white/50"> — {line.meaning}</span>
                          ) : null}
                        </span>
                      </li>
                    )
                  })}
                </ul>
              )}
            </div>

            {/* Campo de comando fixo no rodapé do console */}
            <form
              className="flex flex-wrap items-center gap-2 border-t border-(--console-border) px-4 py-3"
              onSubmit={(event) => {
                event.preventDefault()
                send()
              }}
            >
              <TextField
                aria-label={t.maintenance.commandLabel}
                placeholder={connection === 'connected' ? t.maintenance.commandPlaceholder : t.maintenance.connectFirst}
                value={command}
                onChange={(event) => setCommand(event.target.value)}
                disabled={connection !== 'connected'}
                className="h-9 flex-1 border-white/15 bg-white/8 font-mono text-white placeholder:text-white/35"
              />
              <Button
                type="submit"
                variant="primary"
                size="sm"
                disabled={connection !== 'connected' || !command.trim()}
              >
                <Send aria-hidden className="size-4" />
                {t.maintenance.send}
              </Button>
              <Button
                type="button"
                variant="secondary"
                size="sm"
                disabled={lines.length === 0}
                onClick={() => setLines([])}
              >
                <Eraser aria-hidden className="size-4" />
                {t.maintenance.clear}
              </Button>
              <Button type="button" variant="secondary" size="sm" disabled={lines.length === 0} onClick={copyLog}>
                <Copy aria-hidden className="size-4" />
                {t.maintenance.copy}
              </Button>
              <Tooltip content={t.maintenance.exportDisabled}>
                <span tabIndex={0}>
                  <Button type="button" variant="secondary" size="sm" disabled>
                    <FileDown aria-hidden className="size-4" />
                    {t.maintenance.exportLog}
                  </Button>
                </span>
              </Tooltip>
            </form>
          </div>
        </div>
      </LockedGate>

      <ProtocolDrawer
        open={drawerOpen}
        onClose={() => setDrawerOpen(false)}
        onInsert={(value) => setCommand(value)}
      />

      {/* Parar é ação perigosa: exige confirmação */}
      <Dialog
        open={stopConfirm}
        onClose={() => setStopConfirm(false)}
        title={t.maintenance.stopConfirmTitle}
        icon={<AlertTriangle aria-hidden />}
        footer={
          <>
            <Button variant="ghost" onClick={() => setStopConfirm(false)}>
              {t.results.cancel}
            </Button>
            <Button variant="danger" onClick={stopProcess} data-autofocus>
              <Square aria-hidden className="size-4" />
              {t.maintenance.stopConfirmAction}
            </Button>
          </>
        }
      >
        <p className="text-sm text-ink">{t.maintenance.stopConfirmMessage}</p>
      </Dialog>
    </div>
  )
}
