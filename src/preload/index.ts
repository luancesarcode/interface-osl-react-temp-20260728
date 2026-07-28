import { contextBridge, ipcRenderer } from 'electron'
import type {
  BackendEvent,
  BackendMode,
  BackendSettings,
  ElectronApi,
} from '../shared/backend-contract'

const request = <T>(method: string, params: Record<string, unknown> = {}) =>
  ipcRenderer.invoke('backend:request', method, params) as Promise<T>

const api: ElectronApi = {
  platform: process.platform,
  windowControls: {
    minimize: () => ipcRenderer.send('window:minimize'),
    toggleMaximize: () => ipcRenderer.send('window:toggle-maximize'),
    close: () => ipcRenderer.send('window:close'),
    onMaximizedChange: (callback: (maximized: boolean) => void) => {
      const listener = (_event: unknown, maximized: boolean) => callback(maximized)
      ipcRenderer.on('window:maximized', listener)
      return () => ipcRenderer.removeListener('window:maximized', listener)
    },
  },
  backend: {
    getStatus: () => request('system.get_status'),
    setMode: (mode: BackendMode) => request('system.set_mode', { mode }),
    listPorts: () => request('serial.list_ports'),
    connect: (options = {}) => request('serial.connect', options),
    disconnect: () => request('serial.disconnect'),
    getSettings: () => request('settings.get'),
    updateSettings: (values: Partial<BackendSettings>) =>
      request('settings.update', values as Record<string, unknown>),
    authenticate: (username, password) =>
      request('auth.login', { username, password }),
    startCycle: (options) => request('cycle.start', options),
    stopCycle: () => request('cycle.stop'),
    confirmBarcode: (barcode) => request('cycle.confirm_barcode', { barcode }),
    startAutotest: () => request('autotest.start'),
    sendRaw: (command) => request('maintenance.send_raw', { command }),
    queryRecords: (options) => request('records.query', options),
    createRecord: (dataset, value) => request('records.create', { dataset, value }),
    updateRecord: (dataset, id, value) =>
      request('records.update', { dataset, id, value }),
    deleteRecord: (dataset, id) => request('records.delete', { dataset, id }),
    exportRecords: (dataset) => request('export.xlsx', { dataset }),
    createBackup: () => request('backup.create'),
    listScenarios: () => request('demo.list_scenarios'),
    setScenario: (scenario, seed = 3001) =>
      request('demo.set_scenario', { scenario, seed }),
    resetDemo: () => request('demo.reset'),
    onEvent: (callback: (event: BackendEvent) => void) => {
      const listener = (_event: unknown, value: BackendEvent) => callback(value)
      ipcRenderer.on('backend:event', listener)
      return () => ipcRenderer.removeListener('backend:event', listener)
    },
  },
}

contextBridge.exposeInMainWorld('electronAPI', api)
