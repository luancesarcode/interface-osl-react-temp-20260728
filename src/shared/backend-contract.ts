export type BackendTransport = 'serial'
export type BackendConnectionStatus = 'disconnected' | 'connecting' | 'connected'

export interface BackendStatus {
  api_version: string
  backend_version: string
  transport: BackendTransport
  connection: BackendConnectionStatus
  port: string | null
  baud: number
  reader_id: string
  cycle: Record<string, unknown> | null
  batch: Record<string, unknown> | null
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

export interface SerialPortInfo {
  device: string
  description: string
  hwid: string
  vid: number | null
  pid: number | null
}

export interface BackendEvent {
  name: string
  data: Record<string, unknown>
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

export interface ExportPayload {
  headers: string[]
  rows: Array<Record<string, unknown>>
}

export interface TextFileSaveOptions {
  filename: string
  content: string
}

export interface FileSaveResult {
  path: string
  canceled?: boolean
}

export type UserRole = 'admin' | 'operator'
/** local: conta do SQLite; rad: conta da plataforma RAD espelhada nesta estação. */
export type UserSource = 'local' | 'rad'
export type SessionSource = 'local' | 'rad' | 'rad-offline'

export interface AuthUser {
  username: string
  display_name: string
  role: UserRole
  source: UserSource
  email: string | null
  active: boolean
  must_change_password: boolean
  last_login_at: string | null
  created_at: string
  updated_at: string
}

export interface RadSyncStatus {
  base_url: string
  linked: boolean
  account_email: string | null
  token_expires_at: string | null
  /** Só leituras feitas a partir deste momento são enviadas, salvo sync_history. */
  linked_at: string | null
  sync_history: boolean
  sync_simulated: boolean
  last_sync_at: string | null
  last_error: string | null
  synced: number
  pending: number
  failed: number
  sent?: number
  running?: boolean
}

export interface AuthStatus {
  authenticated: boolean
  user: AuthUser | null
  source: SessionSource | null
  mfa_pending: boolean
  rad: RadSyncStatus
}

/** Aviso de login; a interface traduz pelo código e usa message como alternativa. */
export interface LoginWarning {
  code: string
  message: string
}

export interface LoginResult {
  authenticated: boolean
  mfa_required?: boolean
  user?: AuthUser
  source?: SessionSource
  warnings?: LoginWarning[]
}

export interface OslBackendApi {
  getStatus(): Promise<BackendStatus>
  listPorts(): Promise<{ items: SerialPortInfo[] }>
  connect(options?: { port?: string; baud?: number }): Promise<BackendStatus>
  disconnect(): Promise<BackendStatus>
  getSettings(): Promise<BackendSettings>
  updateSettings(values: Partial<BackendSettings>): Promise<BackendSettings>
  authStatus(): Promise<AuthStatus>
  /** Usuário sem "@" entra como conta local; e-mail entra como conta da plataforma RAD. */
  authenticate(username: string, password: string): Promise<LoginResult>
  verifyMfa(code: string): Promise<LoginResult>
  logout(): Promise<{ authenticated: false }>
  changePassword(currentPassword: string, newPassword: string): Promise<{ changed: boolean; user: AuthUser }>
  listUsers(): Promise<{ items: AuthUser[] }>
  createUser(value: {
    username: string
    display_name: string
    password: string
    role: UserRole
  }): Promise<AuthUser>
  updateUser(
    username: string,
    changes: Partial<Pick<AuthUser, 'display_name' | 'role' | 'active'>>,
  ): Promise<AuthUser>
  resetUserPassword(username: string, password: string): Promise<{ reset: boolean; username: string }>
  radStatus(): Promise<RadSyncStatus>
  radSyncNow(): Promise<RadSyncStatus>
  radConfigure(values: {
    base_url?: string
    sync_simulated?: boolean
    sync_history?: boolean
    /** Devolve à fila as leituras que esgotaram as tentativas de envio. */
    retry_failed?: boolean
  }): Promise<RadSyncStatus>
  radUnlink(): Promise<RadSyncStatus>
  startCycle(options: {
    mode: 'automatic' | 'calibration' | 'erase'
    barcode: string
    continuous?: boolean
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
  exportRecords(
    dataset: string,
    format?: 'xlsx' | 'pdf',
    payload?: ExportPayload,
  ): Promise<{ path: string; format: string; canceled?: boolean }>
  createBackup(): Promise<{ path: string }>
  onEvent(callback: (event: BackendEvent) => void): () => void
}

export interface ElectronApi {
  platform: NodeJS.Platform
  saveTextFile(options: TextFileSaveOptions): Promise<FileSaveResult>
  windowControls: {
    minimize(): void
    toggleMaximize(): void
    close(): void
    onMaximizedChange(callback: (maximized: boolean) => void): () => void
  }
  backend: OslBackendApi
}
