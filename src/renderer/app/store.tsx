import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useReducer,
  useRef,
  type ReactNode,
} from 'react'
import {
  getActiveLanguage,
  persistLanguage,
  setActiveLanguage,
} from '@/content/i18n'
import type {
  ConsoleLine,
  ConnectionStatus,
  DoseRecord,
  Language,
  ReadingMode,
  ReadingStage,
  Theme,
} from '@/types/ui'
import type {
  AuthStatus,
  AuthUser,
  BackendEvent,
  BackendStatus,
  RadSyncStatus,
  SessionSource,
} from '../../shared/backend-contract'
import { backendErrorCode, localizedBackendError } from '@/lib/backendClient'
import { RUNNING_STAGES } from './readingMachine'

/** Sessão do operador. checked=false enquanto o backend ainda não respondeu. */
export interface AuthState {
  checked: boolean
  user: AuthUser | null
  source: SessionSource | null
  mfaPending: boolean
  rad: RadSyncStatus | null
  /** Motivo do último encerramento (ex.: session_expired), exibido na tela de login. */
  endedReason: string | null
}

/** Sem Electron (Vite no navegador, catálogo visual) a interface roda em modo de prévia. */
const PREVIEW_USER: AuthUser = {
  username: 'preview',
  display_name: 'Prévia',
  role: 'admin',
  source: 'local',
  email: null,
  active: true,
  must_change_password: false,
  last_login_at: null,
  created_at: '',
  updated_at: '',
}

const hasBackend = typeof window !== 'undefined' && Boolean(window.electronAPI?.backend)

/** Há ciclo ou lote em andamento: sair da conta esconderia o botão Parar. */
export function isCycleActive(state: { readingStage: ReadingStage }): boolean {
  return state.readingStage === 'stopping' || RUNNING_STAGES.includes(state.readingStage)
}

export function isAdmin(state: { auth: AuthState }): boolean {
  const user = state.auth.user
  return Boolean(user && user.role === 'admin' && !user.must_change_password)
}

/* ---------------------------------- Estado ---------------------------------- */

interface DoseState {
  hp10Msv: number | null
  hp007Msv: number | null
  hp10Counts?: number | null
  hp007Counts?: number | null
  channel: 'hp10' | 'hp007' | null
}

export interface AppState {
  theme: Theme
  language: Language
  soundEnabled: boolean
  connection: ConnectionStatus
  readingStage: ReadingStage
  mode: ReadingMode
  barcode: string
  dose: DoseState
  recentResults: DoseRecord[]
  consoleLines: ConsoleLine[]
  auth: AuthState
  aboutOpen: boolean
  stopNotice: boolean
  automaticCompletion: { totalReadings: number } | null
  backendReady: boolean
  backendError: string | null
}

const initialState: AppState = {
  theme: 'dark',
  language: getActiveLanguage(),
  soundEnabled: true,
  connection: 'disconnected',
  readingStage: 'idle',
  mode: 'automatic',
  barcode: '',
  dose: { hp10Msv: null, hp007Msv: null, channel: null },
  recentResults: [],
  consoleLines: [],
  auth: hasBackend
    ? { checked: false, user: null, source: null, mfaPending: false, rad: null, endedReason: null }
    : { checked: true, user: PREVIEW_USER, source: 'local', mfaPending: false, rad: null, endedReason: null },
  aboutOpen: false,
  stopNotice: false,
  automaticCompletion: null,
  backendReady: false,
  backendError: null,
}

/* ---------------------------------- Ações ----------------------------------- */

type Action =
  | { type: 'SET_THEME'; theme: Theme }
  | { type: 'SET_LANGUAGE'; language: Language }
  | { type: 'TOGGLE_SOUND' }
  | { type: 'CONNECT'; port?: string; baud?: number }
  | { type: 'DISCONNECT' }
  | { type: 'SET_MODE'; mode: ReadingMode }
  | { type: 'SET_BARCODE'; barcode: string }
  | { type: 'START_CYCLE' }
  | { type: 'STOP_CYCLE' }
  | { type: 'RESET_TO_IDLE' }
  | { type: 'CLEAR_RECENT' }
  | { type: 'CLEAR_CONSOLE' }
  | { type: 'APPEND_CONSOLE_LINE'; line: Omit<ConsoleLine, 'id'> }
  | { type: 'AUTH_STATUS'; status: AuthStatus }
  | { type: 'AUTH_SIGNED_IN'; user: AuthUser; source: SessionSource }
  | { type: 'AUTH_SIGNED_OUT'; reason?: string }
  | { type: 'RAD_STATUS'; rad: RadSyncStatus }
  | { type: 'LOGOUT' }
  | { type: 'OPEN_ABOUT' }
  | { type: 'CLOSE_ABOUT' }
  | { type: 'DISMISS_AUTOMATIC_COMPLETION' }
  | { type: 'BACKEND_READY'; status: BackendStatus }
  | { type: 'BACKEND_ERROR'; message: string }
  | { type: 'BACKEND_EXITED'; message: string }
  | { type: 'BACKEND_CONNECTION'; status: ConnectionStatus }
  | { type: 'BACKEND_STAGE'; stage: ReadingStage; barcode?: string; interrupted?: boolean }
  | {
      type: 'BACKEND_SAMPLE'
      channel: 'hp10' | 'hp007'
      counts: number
      doseMsv: number
      stage: ReadingStage
    }
  | {
      type: 'BACKEND_COMPLETED'
      stage: ReadingStage
      record: DoseRecord
      batchActive: boolean
    }
  | { type: 'BACKEND_BATCH_COMPLETED'; stage: ReadingStage; totalReadings: number }

let consoleLineId = 100

function reducer(state: AppState, action: Action): AppState {
  switch (action.type) {
    case 'SET_THEME':
      return { ...state, theme: action.theme }
    case 'SET_LANGUAGE':
      setActiveLanguage(action.language)
      return { ...state, language: action.language }
    case 'TOGGLE_SOUND':
      return { ...state, soundEnabled: !state.soundEnabled }

    case 'CONNECT':
      return {
        ...state,
        connection: 'connecting',
        backendError: null,
        stopNotice: false,
        automaticCompletion: null,
      }
    case 'DISCONNECT':
      return {
        ...state,
        connection: 'disconnected',
        readingStage: 'idle',
        barcode: '',
        dose: { hp10Msv: null, hp007Msv: null, channel: null },
        stopNotice: false,
        automaticCompletion: null,
      }

    case 'SET_MODE':
      return { ...state, mode: action.mode }
    case 'SET_BARCODE':
      return { ...state, barcode: action.barcode }
    case 'START_CYCLE':
      return {
        ...state,
        backendError: null,
        stopNotice: false,
        automaticCompletion: null,
      }

    case 'RESET_TO_IDLE':
      return {
        ...state,
        readingStage: 'idle',
        stopNotice: false,
        dose: { hp10Msv: null, hp007Msv: null, channel: null },
      }

    case 'CLEAR_RECENT':
      return { ...state, recentResults: [] }
    case 'CLEAR_CONSOLE':
      return { ...state, consoleLines: [] }
    case 'APPEND_CONSOLE_LINE':
      return {
        ...state,
        consoleLines: [
          ...state.consoleLines.slice(-999),
          { ...action.line, id: `m-${consoleLineId++}` },
        ],
      }

    case 'AUTH_STATUS':
      return {
        ...state,
        auth: {
          ...state.auth,
          checked: true,
          user: action.status.user,
          source: action.status.source,
          mfaPending: action.status.mfa_pending,
          rad: action.status.rad,
        },
      }
    case 'AUTH_SIGNED_IN':
      return {
        ...state,
        auth: {
          ...state.auth,
          checked: true,
          user: action.user,
          source: action.source,
          mfaPending: false,
          endedReason: null,
        },
      }
    case 'AUTH_SIGNED_OUT':
      return {
        ...state,
        // O próximo usuário não vê leituras nem o console da sessão anterior.
        recentResults: [],
        consoleLines: [],
        auth: {
          ...state.auth,
          checked: true,
          user: null,
          source: null,
          mfaPending: false,
          endedReason: action.reason ?? null,
        },
      }
    case 'RAD_STATUS':
      return { ...state, auth: { ...state.auth, rad: action.rad } }
    case 'OPEN_ABOUT':
      return { ...state, aboutOpen: true }
    case 'CLOSE_ABOUT':
      return { ...state, aboutOpen: false }
    case 'DISMISS_AUTOMATIC_COMPLETION':
      return { ...state, automaticCompletion: null }
    case 'BACKEND_READY':
      return {
        ...state,
        backendReady: true,
        backendError: null,
        connection: action.status.connection,
      }
    case 'BACKEND_ERROR':
      return {
        ...state,
        backendError: action.message,
      }
    case 'BACKEND_EXITED':
      return {
        ...state,
        backendReady: false,
        backendError: action.message,
        connection: 'disconnected',
        readingStage: 'idle',
        automaticCompletion: null,
        // A sessão vive no processo do backend: ao reiniciá-lo é preciso entrar de novo.
        auth: {
          ...state.auth,
          user: null,
          source: null,
          mfaPending: false,
          endedReason: state.auth.user ? 'backend_restarted' : state.auth.endedReason,
        },
      }
    case 'BACKEND_CONNECTION':
      return {
        ...state,
        connection: action.status,
        backendError: null,
        ...(action.status === 'disconnected'
          ? {
              readingStage: 'idle' as ReadingStage,
              dose: { hp10Msv: null, hp007Msv: null, channel: null },
              automaticCompletion: null,
            }
          : {}),
      }
    case 'BACKEND_STAGE':
      return {
        ...state,
        readingStage: action.stage,
        barcode: action.barcode ?? state.barcode,
        stopNotice: action.interrupted ?? state.stopNotice,
      }
    case 'BACKEND_SAMPLE':
      return {
        ...state,
        readingStage: action.stage,
        dose: {
          ...state.dose,
          channel: action.channel,
          [action.channel === 'hp10' ? 'hp10Msv' : 'hp007Msv']: action.doseMsv,
          [action.channel === 'hp10' ? 'hp10Counts' : 'hp007Counts']: action.counts,
        },
      }
    case 'BACKEND_COMPLETED':
      return {
        ...state,
        readingStage: action.batchActive ? 'feeding' : action.stage,
        dose: {
          hp10Msv: action.record.hp10Msv,
          hp007Msv: action.record.hp007Msv,
          hp10Counts: action.record.hp10Counts,
          hp007Counts: action.record.hp007Counts,
          channel: null,
        },
        recentResults: [
          action.record,
          ...state.recentResults.filter((item) => item.id !== action.record.id),
        ].slice(0, 12),
      }
    case 'BACKEND_BATCH_COMPLETED':
      return {
        ...state,
        readingStage: action.stage,
        automaticCompletion: { totalReadings: action.totalReadings },
      }
    default:
      return state
  }
}

/* --------------------------------- Provider ---------------------------------- */

interface AppContextValue {
  state: AppState
  dispatch: React.Dispatch<Action>
}

const AppContext = createContext<AppContextValue | null>(null)

function readInitialTheme(): Theme {
  try {
    const saved = window.localStorage.getItem('osl-theme')
    if (saved === 'light' || saved === 'dark') return saved
  } catch {
    /* armazenamento indisponível: segue preferência do sistema */
  }
  return window.matchMedia?.('(prefers-color-scheme: light)').matches ? 'light' : 'dark'
}

export function AppProvider({ children }: { children: ReactNode }) {
  const [state, rawDispatch] = useReducer(reducer, {
    ...initialState,
    theme: readInitialTheme(),
  })
  const stateRef = useRef(state)
  stateRef.current = state
  const dispatch = useCallback<React.Dispatch<Action>>((action) => {
    const backend = window.electronAPI?.backend
    if (!backend) {
      rawDispatch({
        type: 'BACKEND_ERROR',
        message: 'Backend do equipamento indisponível. Abra o aplicativo pelo Electron.',
      })
      return
    }

    const reportError = (error: unknown) => {
      const code = backendErrorCode(error)
      if (code === 'AUTH_REQUIRED' || code === 'PASSWORD_CHANGE_REQUIRED') {
        // Sessão expirada ou incompleta: a tela de login assume.
        void backend.authStatus().then((status) => rawDispatch({ type: 'AUTH_STATUS', status }))
        return
      }
      rawDispatch({ type: 'BACKEND_ERROR', message: localizedBackendError(error) })
    }

    switch (action.type) {
      case 'LOGOUT':
        void backend
          .logout()
          .then(() => rawDispatch({ type: 'AUTH_SIGNED_OUT', reason: 'logout' }))
          .catch(reportError)
        return
      case 'CONNECT':
        rawDispatch(action)
        void backend
          .connect({ port: action.port, baud: action.baud })
          .catch(reportError)
        return
      case 'DISCONNECT':
        void backend.disconnect().catch(reportError)
        return
      case 'START_CYCLE':
        rawDispatch(action)
        void backend
          .startCycle({
            mode: stateRef.current.mode,
            barcode: stateRef.current.barcode || '0080019824',
            continuous: stateRef.current.mode === 'automatic',
          })
          .catch(reportError)
        return
      case 'STOP_CYCLE':
        void backend.stopCycle().catch(reportError)
        return
      case 'RESET_TO_IDLE':
        rawDispatch(action)
        void backend.stopCycle().catch(reportError)
        return
      default:
        rawDispatch(action)
    }
  }, [])

  useEffect(() => {
    const backend = window.electronAPI?.backend
    if (!backend) return
    const backendApi = backend

    function handleEvent(event: BackendEvent) {
      const data = event.data
      switch (event.name) {
        case 'backend.ready':
          void backendApi.getStatus()
            .then((status) => rawDispatch({ type: 'BACKEND_READY', status }))
            .catch((error: unknown) =>
              rawDispatch({
                type: 'BACKEND_ERROR',
                message: error instanceof Error ? error.message : String(error),
              }),
            )
          break
        case 'backend.exited':
          rawDispatch({
            type: 'BACKEND_EXITED',
            message: String(data.message ?? 'Backend encerrado inesperadamente.'),
          })
          break
        case 'connection.changed':
          rawDispatch({
            type: 'BACKEND_CONNECTION',
            status: String(data.status) as ConnectionStatus,
          })
          break
        case 'console.line':
          rawDispatch({
            type: 'APPEND_CONSOLE_LINE',
            line: {
              time: String(data.time ?? ''),
              type: String(data.type) as ConsoleLine['type'],
              raw: String(data.raw ?? ''),
              meaning: typeof data.meaning === 'string' ? data.meaning : undefined,
            },
          })
          break
        case 'cycle.state_changed':
          rawDispatch({
            type: 'BACKEND_STAGE',
            stage: String(data.stage) as ReadingStage,
            barcode: typeof data.barcode === 'string' ? data.barcode : undefined,
            interrupted: data.interrupted === true,
          })
          break
        case 'barcode.received':
          if (typeof data.barcode === 'string') {
            rawDispatch({ type: 'SET_BARCODE', barcode: data.barcode })
          }
          break
        case 'sample.received':
          rawDispatch({
            type: 'BACKEND_SAMPLE',
            channel: String(data.channel) as 'hp10' | 'hp007',
            counts: Number(data.counts),
            doseMsv: Number(data.dose_msv),
            stage: String(data.stage) as ReadingStage,
          })
          break
        case 'cycle.completed': {
          const record = backendRecordToDoseRecord(data.record as Record<string, unknown>)
          rawDispatch({
            type: 'BACKEND_COMPLETED',
            stage: String(data.stage) as ReadingStage,
            record,
            batchActive: data.batch_active === true,
          })
          break
        }
        case 'batch.completed':
          rawDispatch({
            type: 'BACKEND_BATCH_COMPLETED',
            stage: String(data.stage) as ReadingStage,
            totalReadings: Number(data.total_readings),
          })
          break
        case 'fault.raised':
          rawDispatch({
            type: 'BACKEND_STAGE',
            stage: String(data.stage ?? 'timeout') as ReadingStage,
          })
          break
        case 'auth.changed':
          if (data.authenticated === true && data.user) {
            rawDispatch({
              type: 'AUTH_SIGNED_IN',
              user: data.user as unknown as AuthUser,
              source: String(data.source) as SessionSource,
            })
            refreshAuth()
          } else {
            rawDispatch({
              type: 'AUTH_SIGNED_OUT',
              reason: typeof data.reason === 'string' ? data.reason : undefined,
            })
          }
          break
        case 'rad.sync_changed':
          rawDispatch({ type: 'RAD_STATUS', rad: data as unknown as RadSyncStatus })
          break
      }
    }

    function refreshAuth() {
      void backendApi.authStatus()
        .then((status) => rawDispatch({ type: 'AUTH_STATUS', status }))
        .catch(() => {
          /* backend ainda iniciando: backend.ready repete a consulta. */
        })
    }

    const unsubscribe = backendApi.onEvent((event) => {
      handleEvent(event)
      if (event.name === 'backend.ready') refreshAuth()
    })
    void backendApi.getStatus()
      .then((status) => rawDispatch({ type: 'BACKEND_READY', status }))
      .catch(() => {
        /* O evento backend.ready fará uma nova tentativa após a inicialização. */
      })
    refreshAuth()
    return unsubscribe
  }, [])

  // Tema: aplica no <html> e persiste a escolha.
  useEffect(() => {
    document.documentElement.dataset.theme = state.theme
    try {
      window.localStorage.setItem('osl-theme', state.theme)
    } catch {
      /* ignora */
    }
  }, [state.theme])

  useEffect(() => {
    document.documentElement.lang = state.language
    persistLanguage(state.language)
  }, [state.language])

  // Somente em desenvolvimento: expõe o dispatch para automação de validação visual.
  useEffect(() => {
    if (import.meta.env.DEV) {
      ;(window as unknown as { __oslDispatch?: React.Dispatch<Action> }).__oslDispatch = dispatch
    }
  }, [dispatch])

  const value = useMemo(() => ({ state, dispatch }), [state, dispatch])
  return <AppContext.Provider value={value}>{children}</AppContext.Provider>
}

function backendRecordToDoseRecord(value: Record<string, unknown>): DoseRecord {
  return {
    id: String(value.id),
    time: String(value.time),
    dosimeterId: String(value.dosimeter_id),
    readerId: String(value.reader_id),
    hp10Counts: Number(value.hp10_counts),
    hp007Counts: Number(value.hp007_counts),
    hp10Msv: Number(value.hp10_msv),
    hp007Msv: Number(value.hp007_msv),
    baselineHp10Counts: Number(value.baseline_hp10_counts),
    baselineHp007Counts: Number(value.baseline_hp007_counts),
    eccHp10: Number(value.ecc_hp10),
    eccHp007: Number(value.ecc_hp007),
    readerRcf: Number(value.reader_rcf),
    status: String(value.status) as DoseRecord['status'],
  }
}

export function useApp(): AppContextValue {
  const ctx = useContext(AppContext)
  if (!ctx) throw new Error('useApp deve ser usado dentro de AppProvider')
  return ctx
}

export function useAppState(): AppState {
  return useApp().state
}

export function useAppDispatch(): React.Dispatch<Action> {
  return useApp().dispatch
}
