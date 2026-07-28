import { app, BrowserWindow, ipcMain } from 'electron'
import path from 'path'
import type { BackendEvent } from '../shared/backend-contract'
import { BackendProcess } from './backendProcess'

let mainWindow: BrowserWindow | null = null
const allowedBackendMethods = new Set([
  'system.get_status',
  'system.set_mode',
  'serial.list_ports',
  'serial.connect',
  'serial.disconnect',
  'settings.get',
  'settings.update',
  'auth.login',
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
  'demo.list_scenarios',
  'demo.set_scenario',
  'demo.reset',
])

function forwardBackendEvent(event: BackendEvent) {
  if (mainWindow && !mainWindow.isDestroyed()) {
    mainWindow.webContents.send('backend:event', event)
  }
}

const backend = new BackendProcess(forwardBackendEvent)

function createWindow() {
  mainWindow = new BrowserWindow({
    width: 1366,
    height: 800,
    minWidth: 1180,
    minHeight: 720,
    frame: false,
    show: false,
    backgroundColor: '#0b111a',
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

ipcMain.handle(
  'backend:request',
  async (_event, method: unknown, params: unknown) => {
    if (typeof method !== 'string' || !allowedBackendMethods.has(method)) {
      throw new Error('Método de backend não permitido.')
    }
    if (params !== undefined && (typeof params !== 'object' || params === null || Array.isArray(params))) {
      throw new Error('Parâmetros inválidos.')
    }
    return backend.request(method, (params ?? {}) as Record<string, unknown>)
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
