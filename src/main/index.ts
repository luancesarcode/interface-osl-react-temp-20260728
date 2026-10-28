import { app, BrowserWindow, dialog, ipcMain } from 'electron'
import { writeFile } from 'node:fs/promises'
import path from 'path'
import type { BackendEvent } from '../shared/backend-contract'
import { BackendProcess } from './backendProcess'

let mainWindow: BrowserWindow | null = null
const allowedBackendMethods = new Set([
  'system.get_status',
  'serial.list_ports',
  'equipment.connect',
  'equipment.disconnect',
  'settings.get',
  'settings.update',
  'auth.status',
  'auth.login',
  'auth.verify_mfa',
  'auth.logout',
  'auth.change_password',
  'users.list',
  'users.create',
  'users.update',
  'users.reset_password',
  'rad.status',
  'rad.sync_now',
  'rad.configure',
  'rad.unlink',
  'cycle.start',
  'cycle.stop',
  'cycle.confirm_barcode',
  'autotest.start',
  'maintenance.send_raw',
  'records.query',
  'records.create',
  'records.update',
  'records.delete',
  'export.xlsx',
  'export.pdf',
  'backup.create',
])

function forwardBackendEvent(event: BackendEvent) {
  if (mainWindow && !mainWindow.isDestroyed()) {
    mainWindow.webContents.send('backend:event', event)
  }
}

const backend = new BackendProcess(forwardBackendEvent)

function exportDatasetFileName(dataset: string, format: 'xlsx' | 'pdf'): string {
  const safeDataset = dataset.replace(/[^a-zA-Z0-9_-]+/g, '_') || 'exportacao'
  const stamp = new Date()
    .toISOString()
    .replace(/[-:]/g, '')
    .replace(/\.\d{3}Z$/, '')
    .replace('T', '_')
  return `${safeDataset}_${stamp}.${format}`
}

function ensureExportExtension(filePath: string, format: 'xlsx' | 'pdf'): string {
  const extension = `.${format}`
  return filePath.toLowerCase().endsWith(extension) ? filePath : `${filePath}${extension}`
}

function ensureLogExtension(filePath: string): string {
  const lower = filePath.toLowerCase()
  return lower.endsWith('.log') || lower.endsWith('.txt') ? filePath : `${filePath}.log`
}

function createWindow() {
  mainWindow = new BrowserWindow({
    width: 1366,
    height: 800,
    minWidth: 1180,
    minHeight: 720,
    frame: false,
    show: false,
    backgroundColor: '#0b111a',
    icon: path.join(__dirname, '../../dist/imagens/iconeOSL.ico'),
    webPreferences: {
      preload: path.join(__dirname, '../preload/index.js'),
      contextIsolation: true,
      nodeIntegration: false,
    },
  })

  mainWindow.once('ready-to-show', () => {
    mainWindow?.show()
  })

  mainWindow.on('maximize', () => mainWindow?.webContents.send('window:maximized', true))
  mainWindow.on('unmaximize', () => mainWindow?.webContents.send('window:maximized', false))

  if (process.env.NODE_ENV === 'development') {
    mainWindow.loadURL('http://localhost:5173')
  } else {
    mainWindow.loadFile(path.join(__dirname, '../../dist/index.html'))
  }

  mainWindow.on('closed', () => {
    mainWindow = null
  })
}

// Controles visuais da janela (apenas gerenciamento da própria janela;
// nenhum IPC de hardware, banco de dados ou arquivos é exposto).
ipcMain.on('window:minimize', () => mainWindow?.minimize())
ipcMain.on('window:toggle-maximize', () => {
  if (!mainWindow) return
  if (mainWindow.isMaximized()) mainWindow.unmaximize()
  else mainWindow.maximize()
})
ipcMain.on('window:close', () => mainWindow?.close())

ipcMain.handle('file:save-text', async (_event, options: unknown) => {
  if (
    typeof options !== 'object' ||
    options === null ||
    Array.isArray(options) ||
    typeof (options as { filename?: unknown }).filename !== 'string' ||
    typeof (options as { content?: unknown }).content !== 'string'
  ) {
    throw new Error('Conteúdo de arquivo inválido.')
  }
  if (!mainWindow) throw new Error('Janela principal indisponível.')

  const { filename, content } = options as { filename: string; content: string }
  const safeFilename = filename.replace(/[<>:"/\\|?*\x00-\x1F]/g, '_') || 'oslmeter.log'
  const result = await dialog.showSaveDialog(mainWindow, {
    title: 'Exportar log serial',
    defaultPath: path.join(app.getPath('downloads'), safeFilename),
    filters: [{ name: 'Arquivo de log', extensions: ['log', 'txt'] }],
    properties: ['createDirectory', 'showOverwriteConfirmation'],
  })
  if (result.canceled || !result.filePath) {
    return { canceled: true, path: '' }
  }

  const destination = ensureLogExtension(result.filePath)
  await writeFile(destination, content, 'utf8')
  return { canceled: false, path: destination }
})

ipcMain.handle(
  'backend:request',
  async (_event, method: unknown, params: unknown) => {
    if (typeof method !== 'string' || !allowedBackendMethods.has(method)) {
      throw new Error('Método de backend não permitido.')
    }
    if (params !== undefined && (typeof params !== 'object' || params === null || Array.isArray(params))) {
      throw new Error('Parâmetros inválidos.')
    }
    const requestParams = (params ?? {}) as Record<string, unknown>

    if (method === 'export.xlsx' || method === 'export.pdf') {
      const format = method === 'export.pdf' ? 'pdf' : 'xlsx'
      const dataset = typeof requestParams.dataset === 'string' ? requestParams.dataset : 'readings'
      if (!mainWindow) throw new Error('Janela principal indisponível.')
      const result = await dialog.showSaveDialog(mainWindow, {
        title: format === 'pdf' ? 'Salvar relatório' : 'Exportar tabela',
        defaultPath: path.join(app.getPath('downloads'), exportDatasetFileName(dataset, format)),
        filters:
          format === 'pdf'
            ? [{ name: 'Documento PDF', extensions: ['pdf'] }]
            : [{ name: 'Planilha Excel', extensions: ['xlsx'] }],
        properties: ['createDirectory', 'showOverwriteConfirmation'],
      })

      if (result.canceled || !result.filePath) {
        return { canceled: true, path: '', format }
      }

      return backend.request(method, {
        ...requestParams,
        destination: ensureExportExtension(result.filePath, format),
      })
    }

    return backend.request(method, requestParams)
  },
)

app.whenReady().then(() => {
  createWindow()
  void backend.start().catch((error) => {
    forwardBackendEvent({
      name: 'backend.exited',
      data: {
        message: error instanceof Error ? error.message : String(error),
        unexpected: true,
      },
    })
  })
})

app.on('window-all-closed', () => {
  if (process.platform !== 'darwin') {
    app.quit()
  }
})

app.on('activate', () => {
  if (mainWindow === null) {
    createWindow()
  }
})

app.on('before-quit', (event) => {
  if (process.exitCode === 0) return
  event.preventDefault()
  process.exitCode = 0
  void backend.stop().finally(() => app.quit())
})
