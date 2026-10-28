import { contextBridge, ipcRenderer } from 'electron'
import type {
  BackendEvent,
  BackendSettings,
  ElectronApi,
  ExportPayload,
  TextFileSaveOptions,
} from '../shared/backend-contract'

const request = <T>(method: string, params: Record<string, unknown> = {}) =>
  ipcRenderer.invoke('backend:request', method, params) as Promise<T>

const api: ElectronApi = {
  platform: process.platform,
  saveTextFile: (options: TextFileSaveOptions) =>
    ipcRenderer.invoke('file:save-text', options) as Promise<{ path: string; canceled?: boolean }>,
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
    listPorts: () => request('serial.list_ports'),
    connect: (options = {}) => request('equipment.connect', options),
    disconnect: () => request('equipment.disconnect'),
    getSettings: () => request('settings.get'),
    updateSettings: (values: Partial<BackendSettings>) =>
      request('settings.update', values as Record<string, unknown>),
    authStatus: () => request('auth.status'),
    authenticate: (username, password) =>
      request('auth.login', { username, password }),
    verifyMfa: (code) => request('auth.verify_mfa', { code }),
    logout: () => request('auth.logout'),
    changePassword: (currentPassword, newPassword) =>
      request('auth.change_password', {
        current_password: currentPassword,
        new_password: newPassword,
      }),
    listUsers: () => request('users.list'),
    createUser: (value) => request('users.create', value),
    updateUser: (username, changes) => request('users.update', { username, ...changes }),
    resetUserPassword: (username, password) =>
      request('users.reset_password', { username, password }),
    radStatus: () => request('rad.status'),
    radSyncNow: () => request('rad.sync_now'),
    radConfigure: (values) => request('rad.configure', values),
    radUnlink: () => request('rad.unlink'),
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
    exportRecords: (dataset, format = 'xlsx', payload?: ExportPayload) =>
      request(format === 'pdf' ? 'export.pdf' : 'export.xlsx', { dataset, ...payload }),
    createBackup: () => request('backup.create'),
    onEvent: (callback: (event: BackendEvent) => void) => {
      const listener = (_event: unknown, value: BackendEvent) => callback(value)
      ipcRenderer.on('backend:event', listener)
      return () => ipcRenderer.removeListener('backend:event', listener)
    },
  },
}

contextBridge.exposeInMainWorld('electronAPI', api)
