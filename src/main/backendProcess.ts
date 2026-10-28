import { app } from 'electron'
import { spawn, type ChildProcessWithoutNullStreams } from 'child_process'
import { createInterface } from 'readline'
import path from 'path'
import type { BackendEvent } from '../shared/backend-contract'

interface JsonRpcResponse {
  jsonrpc: '2.0'
  id?: number
  result?: unknown
  error?: {
    code: string
    message: string
    data?: unknown
  }
  method?: string
  params?: BackendEvent
}

/**
 * Relatórios e chamadas à API RAD podem levar mais tempo. O login RAD de um
 * administrador faz até 5 requisições de 15 s; o prazo cobre o pior caso.
 */
const SLOW_METHODS = new Map([
  ['export.pdf', 60_000],
  ['rad.sync_now', 60_000],
  ['auth.login', 120_000],
  ['auth.verify_mfa', 120_000],
])

interface PendingRequest {
  resolve: (value: unknown) => void
  reject: (reason: Error) => void
  timer: ReturnType<typeof setTimeout>
}

export class BackendProcess {
  private child: ChildProcessWithoutNullStreams | null = null
  private requestId = 0
  private pending = new Map<number, PendingRequest>()
  private startPromise: Promise<void> | null = null
  private readyResolve: (() => void) | null = null
  private stopping = false

  constructor(private readonly onEvent: (event: BackendEvent) => void) {}

  start(): Promise<void> {
    if (this.child && !this.child.killed && this.startPromise) return this.startPromise
    this.stopping = false
    this.startPromise = new Promise<void>((resolve, reject) => {
      this.readyResolve = resolve
      const timer = setTimeout(() => {
        reject(new Error('O backend Python não respondeu ao handshake em 15 segundos.'))
      }, 15_000)

      const packaged = app.isPackaged
      const root = path.resolve(__dirname, '../..')
      const dataDir = path.join(app.getPath('userData'), 'runtime')
      const command = packaged
        ? path.join(process.resourcesPath, 'backend', 'osl-backend.exe')
        : process.env.OSL_PYTHON || 'python'
      const serialPort = process.env.OSL_SERIAL_PORT || 'COM7'
      const args = packaged
        ? ['--data-dir', dataDir, '--transport', 'serial', '--port', serialPort]
        : [
            '-u',
            '-m',
            'osl_backend',
            '--data-dir',
            dataDir,
            '--transport',
            'serial',
            '--port',
            serialPort,
          ]
      const pythonPath = path.join(root, 'backend', 'src')
      const env = {
        ...process.env,
        PYTHONIOENCODING: 'utf-8',
        PYTHONUNBUFFERED: '1',
        OSL_DATA_DIR: dataDir,
        ...(packaged
          ? {}
          : {
              PYTHONPATH: process.env.PYTHONPATH
                ? `${pythonPath}${path.delimiter}${process.env.PYTHONPATH}`
                : pythonPath,
            }),
      }

      try {
        this.child = spawn(command, args, {
          cwd: packaged ? process.resourcesPath : root,
          env,
          windowsHide: true,
          shell: false,
          stdio: ['pipe', 'pipe', 'pipe'],
        })
      } catch (error) {
        clearTimeout(timer)
        reject(error)
        return
      }

      const lines = createInterface({ input: this.child.stdout })
      lines.on('line', (line) => {
        try {
          const message = JSON.parse(line) as JsonRpcResponse
          if (message.method === 'event' && message.params) {
            this.onEvent(message.params)
            if (message.params.name === 'backend.ready') {
              clearTimeout(timer)
              this.readyResolve?.()
              this.readyResolve = null
            }
            return
          }
          if (typeof message.id === 'number') {
            const pending = this.pending.get(message.id)
            if (!pending) return
            this.pending.delete(message.id)
            clearTimeout(pending.timer)
            if (message.error) {
              const error = new Error(message.error.message)
              error.name = message.error.code
              pending.reject(error)
            } else {
              pending.resolve(message.result)
            }
          }
        } catch (error) {
          console.error('[backend] Resposta inválida:', line, error)
        }
      })

      this.child.stderr.on('data', (chunk: Buffer) => {
        const text = chunk.toString('utf8').trim()
        if (text) console.error(`[backend] ${text}`)
      })

      this.child.on('error', (error) => {
        clearTimeout(timer)
        this.rejectAll(error)
        if (this.readyResolve) {
          reject(error)
          this.readyResolve = null
        }
        this.onEvent({
          name: 'backend.exited',
          data: { message: error.message, unexpected: !this.stopping },
        })
      })

      this.child.on('exit', (code, signal) => {
        clearTimeout(timer)
        this.rejectAll(new Error(`Backend encerrado (código ${code ?? '-'}, sinal ${signal ?? '-'})`))
        this.child = null
        this.startPromise = null
        this.onEvent({
          name: 'backend.exited',
          data: { code, signal, unexpected: !this.stopping },
        })
      })
    })
    return this.startPromise
  }

  async request<T>(method: string, params: Record<string, unknown> = {}): Promise<T> {
    await this.start()
    if (!this.child || this.child.killed) {
      throw new Error('Backend indisponível.')
    }
    const id = ++this.requestId
    const payload = JSON.stringify({ jsonrpc: '2.0', id, method, params })
    return new Promise<T>((resolve, reject) => {
      const timer = setTimeout(() => {
        this.pending.delete(id)
        reject(new Error(`Timeout ao executar ${method}`))
      }, SLOW_METHODS.get(method) ?? 15_000)
      this.pending.set(id, {
        resolve: (value) => resolve(value as T),
        reject,
        timer,
      })
      this.child?.stdin.write(`${payload}\n`, 'utf8', (error) => {
        if (!error) return
        const pending = this.pending.get(id)
        if (!pending) return
        clearTimeout(pending.timer)
        this.pending.delete(id)
        reject(error)
      })
    })
  }

  async stop(): Promise<void> {
    this.stopping = true
    const child = this.child
    if (!child) return
    child.stdin.end()
    await new Promise<void>((resolve) => {
      const timeout = setTimeout(() => {
        if (!child.killed) child.kill()
        resolve()
      }, 1_500)
      child.once('exit', () => {
        clearTimeout(timeout)
        resolve()
      })
    })
  }

  private rejectAll(error: Error) {
    for (const [id, pending] of this.pending) {
      clearTimeout(pending.timer)
      pending.reject(error)
      this.pending.delete(id)
    }
  }
}
