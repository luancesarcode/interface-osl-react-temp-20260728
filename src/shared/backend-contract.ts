export type BackendMode = 'demo' | 'hardware'
export type BackendConnectionStatus = 'disconnected' | 'connecting' | 'connected'

export interface BackendStatus {
  api_version: string
  backend_version: string
  mode: BackendMode
  scenario: string
  connection: BackendConnectionStatus
  port: string | null
  baud: number
  reader_id: string
  cycle: Record<string, unknown> | null
  last_fault: BackendFault | null
  database_path: string
  capabilities: string[]
}

export interface BackendFault {
  code: string
  message: string
  stage?: string
  cycle_id?: string | null
}

export interface BackendEvent {
  name: string
  data: Record<string, unknown>
}

export interface SerialPortInfo {
  device: string
  description: string
  hwid: string
  vid: number | null
  pid: number | null
}

export interface BackendSettings {
  mode: 'automatic' | 'calibration'
  preset_name: string
  pmt_gain: number
  read_time_ms: number
  read_led_power: number
  erase_time_ms: number
  erase_led_power: number
  baseline_hp10_counts: number
  baseline_hp007_counts: number
  updated_at: string
}

export interface RecordQueryResult<T = Record<string, unknown>> {
  items: T[]
  total: number
  limit: number
  offset: number
}

export interface DemoScenario {
  name: string
  fault: string | null
  delivery: string
  speed: number
}

export interface OslBackendApi {
  getStatus(): Promise<BackendStatus>
  setMode(mode: BackendMode): Promise<BackendStatus>
  listPorts(): Promise<{ items: SerialPortInfo[] }>
  connect(options?: { port?: string; baud?: number; seed?: number }): Promise<BackendStatus>
  disconnect(): Promise<BackendStatus>
  getSettings(): Promise<BackendSettings>
  updateSettings(values: Partial<BackendSettings>): Promise<BackendSettings>
  authenticate(
    username: string,
    password: string,
  ): Promise<{ authenticated: boolean; username: string; must_change_password: boolean }>
  startCycle(options: {
    mode: 'automatic' | 'calibration' | 'erase'
    barcode: string
  }): Promise<Record<string, unknown>>
  stopCycle(): Promise<{ stopped: boolean; reason?: string }>
  confirmBarcode(barcode: string): Promise<{ confirmed: boolean; barcode: string }>
  startAutotest(): Promise<{ started: boolean }>
  sendRaw(command: string): Promise<{ sent: boolean; command: string }>
  queryRecords<T = Record<string, unknown>>(options: {
    dataset: 'readings' | 'background' | 'dosimeters' | 'readers' | 'autotests'
    search?: string
    limit?: number
    offset?: number
  }): Promise<RecordQueryResult<T>>
  createRecord<T = Record<string, unknown>>(
    dataset: 'dosimeters' | 'readers',
    value: Record<string, unknown>,
  ): Promise<T>
  updateRecord<T = Record<string, unknown>>(
    dataset: 'dosimeters' | 'readers',
    id: string,
    value: Record<string, unknown>,
  ): Promise<T>
  deleteRecord(
    dataset: 'dosimeters' | 'readers',
    id: string,
  ): Promise<{ deleted: boolean }>
  exportRecords(dataset: string): Promise<{ path: string; format: string }>
  createBackup(): Promise<{ path: string }>
  listScenarios(): Promise<{ items: DemoScenario[] }>
  setScenario(scenario: string, seed?: number): Promise<{ scenario: string }>
  resetDemo(): Promise<{ reset: boolean }>
  onEvent(callback: (event: BackendEvent) => void): () => void
}

export interface ElectronApi {
  platform: NodeJS.Platform
  windowControls: {
    minimize(): void
    toggleMaximize(): void
    close(): void
    onMaximizedChange(callback: (maximized: boolean) => void): () => void
  }
  backend: OslBackendApi
}
