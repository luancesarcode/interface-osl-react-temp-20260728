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
  barcodeFixtures,
  dosimeterFixtures,
  readerFixtures,
  recentReadingFixtures,
} from '@/mocks/fixtures'
import {
  calculateCountsFromDoseMsv,
  DEFAULT_BASELINE_COUNTS,
  determineReadingStatus,
} from '@/lib/dose'
import {
  getActiveLanguage,
  persistLanguage,
  setActiveLanguage,
} from '@/content/i18n'
import type {
  AutotestOutcome,
  ConnectionStatus,
  DoseRecord,
  Language,
  ProtectedArea,
  ReadingMode,
  ReadingStage,
  ResultsVariant,
  ScenarioId,
  Theme,
} from '@/types/ui'
import {
  doseTargets,
  easeOutCubic,
  nextStage,
  round3,
  stageMeta,
  type CyclePlan,
} from './readingMachine'
import type { BackendEvent, BackendMode, BackendStatus } from '../../shared/backend-contract'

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
  resultsVariant: ResultsVariant
  autotestOutcome: AutotestOutcome
  adminUnlocked: boolean
  loginOpen: boolean
  loginArea: ProtectedArea | null
  aboutOpen: boolean
  scenarioId: ScenarioId
  /** Cenário fixou o estado atual: a simulação fica pausada até ação do usuário. */
  pinned: boolean
  cycleCount: number
  cyclePlan: CyclePlan
  doseProgress: number
  stopNotice: boolean
  backendReady: boolean
  backendMode: BackendMode
  backendScenario: string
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
  recentResults: recentReadingFixtures,
  resultsVariant: 'filled',
  autotestOutcome: 'success',
  adminUnlocked: false,
  loginOpen: false,
  loginArea: null,
  aboutOpen: false,
  scenarioId: 'operacao-normal',
  pinned: false,
  cycleCount: 0,
  cyclePlan: 'ready',
  doseProgress: 0,
  stopNotice: false,
  backendReady: false,
  backendMode: 'demo',
  backendScenario: 'normal_rapido',
  backendError: null,
}

/* ---------------------------------- Ações ----------------------------------- */

type Action =
  | { type: 'SET_THEME'; theme: Theme }
  | { type: 'SET_LANGUAGE'; language: Language }
  | { type: 'TOGGLE_SOUND' }
  | { type: 'CONNECT'; port?: string; baud?: number }
  | { type: 'CONNECTION_READY' }
  | { type: 'DISCONNECT' }
  | { type: 'SET_MODE'; mode: ReadingMode }
  | { type: 'SET_BARCODE'; barcode: string }
  | { type: 'START_CYCLE' }
  | { type: 'STOP_CYCLE' }
  | { type: 'RESET_TO_IDLE' }
  | { type: 'ADVANCE' }
  | { type: 'TICK_DOSE' }
  | { type: 'CLEAR_RECENT' }
  | { type: 'APPLY_SCENARIO'; scenario: ScenarioId }
  | { type: 'OPEN_LOGIN'; area: ProtectedArea | null }
  | { type: 'CLOSE_LOGIN' }
  | { type: 'LOGIN_SUCCESS' }
  | { type: 'OPEN_ABOUT' }
  | { type: 'CLOSE_ABOUT' }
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
  | { type: 'BACKEND_COMPLETED'; stage: ReadingStage; record: DoseRecord }
  | { type: 'BACKEND_MODE_CHANGED'; mode: BackendMode }
  | { type: 'BACKEND_SCENARIO_CHANGED'; scenario: string }
  | { type: 'CHANGE_BACKEND_MODE'; mode: BackendMode }
  | { type: 'CHANGE_BACKEND_SCENARIO'; scenario: string }

const DOSE_TICK_MS = 120

function planForCycle(state: AppState): CyclePlan {
  if (state.scenarioId === 'falha-mecanica') return 'mechanical'
  if (state.scenarioId === 'timeout') return 'timeout'
  return state.cycleCount % 3 === 2 ? 'erase' : 'ready'
}

function completedRecord(state: AppState): DoseRecord {
  const dosimeterId = state.barcode || barcodeFixtures[0]
  const dosimeter = dosimeterFixtures.find((item) => item.id === dosimeterId) ?? dosimeterFixtures[0]
  const reader = readerFixtures.find((item) => item.active) ?? readerFixtures[0]
  const hp10Msv = state.dose.hp10Msv ?? 0
  const hp007Msv = state.dose.hp007Msv ?? 0
  const snapshot = {
    baselineHp10Counts: DEFAULT_BASELINE_COUNTS,
    baselineHp007Counts: DEFAULT_BASELINE_COUNTS,
    eccHp10: dosimeter.eccHp10,
    eccHp007: dosimeter.eccHp007,
    readerRcf: reader.rcf,
  }
  const counts = {
    hp10Counts: calculateCountsFromDoseMsv(
      hp10Msv,
      snapshot.baselineHp10Counts,
      snapshot.eccHp10,
      snapshot.readerRcf,
    ),
    hp007Counts: calculateCountsFromDoseMsv(
      hp007Msv,
      snapshot.baselineHp007Counts,
      snapshot.eccHp007,
      snapshot.readerRcf,
    ),
  }

  return {
    id: `session-${Date.now()}`,
    time: new Date().toISOString(),
    dosimeterId,
    readerId: reader.id,
    ...counts,
    ...snapshot,
    hp10Msv,
    hp007Msv,
    status: determineReadingStatus(
      counts,
      snapshot.baselineHp10Counts,
      snapshot.baselineHp007Counts,
    ),
  }
}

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
      return { ...state, connection: 'connecting', pinned: false, stopNotice: false }
    case 'CONNECTION_READY':
      return {
        ...state,
        connection: 'connected',
        readingStage: 'idle',
        dose: { hp10Msv: null, hp007Msv: null, channel: null },
      }
    case 'DISCONNECT':
      return {
        ...state,
        connection: 'disconnected',
        readingStage: 'idle',
        pinned: true,
        barcode: '',
        dose: { hp10Msv: null, hp007Msv: null, channel: null },
        stopNotice: false,
      }

    case 'SET_MODE':
      return { ...state, mode: action.mode }
    case 'SET_BARCODE':
      return { ...state, barcode: action.barcode }

    case 'START_CYCLE': {
      if (state.connection !== 'connected') return state
      const cyclePlan = planForCycle(state)
      return {
        ...state,
        readingStage: 'feeding',
        pinned: false,
        cyclePlan,
        dose: { hp10Msv: null, hp007Msv: null, channel: null },
        doseProgress: 0,
        stopNotice: false,
      }
    }

    case 'STOP_CYCLE': {
      if (!stageMeta[state.readingStage].transient) return state
      return { ...state, readingStage: 'stopping', pinned: false, stopNotice: true }
    }

    case 'RESET_TO_IDLE':
      return {
        ...state,
        readingStage: 'idle',
        pinned: true,
        stopNotice: false,
        dose: { hp10Msv: null, hp007Msv: null, channel: null },
      }

    case 'ADVANCE': {
      const next = nextStage(state.readingStage, state.cyclePlan, state.mode)
      if (!next) return state

      if (next === 'barcode') {
        const barcode = barcodeFixtures[state.cycleCount % barcodeFixtures.length]
        return { ...state, readingStage: next, barcode, cycleCount: state.cycleCount + 1 }
      }
      if (next === 'reading-hp10') {
        return { ...state, readingStage: next, doseProgress: 0, dose: { ...state.dose, channel: 'hp10' } }
      }
      if (next === 'reading-hp007') {
        const targets = doseTargets(state.barcode, state.cyclePlan)
        return {
          ...state,
          readingStage: next,
          doseProgress: 0,
          dose: {
            hp10Msv: targets.hp10Msv,
            hp007Msv: state.dose.hp007Msv,
            channel: 'hp007',
          },
        }
      }
      if (next === 'erasing' || next === 'ejecting') {
        const targets =
          state.mode === 'erase'
            ? { hp10Msv: 0, hp007Msv: 0 }
            : doseTargets(state.barcode, state.cyclePlan)
        return {
          ...state,
          readingStage: next,
          dose: {
            hp10Msv: targets.hp10Msv,
            hp007Msv: targets.hp007Msv,
            channel: null,
          },
        }
      }
      if (next === 'completed-ready' || next === 'completed-erase') {
        const record = completedRecord(state)
        return {
          ...state,
          readingStage: next,
          recentResults: [record, ...state.recentResults].slice(0, 12),
        }
      }
      if (next === 'idle') {
        return {
          ...state,
          readingStage: next,
          dose: { hp10Msv: null, hp007Msv: null, channel: null },
        }
      }
      return { ...state, readingStage: next }
    }

    case 'TICK_DOSE': {
      const channel = state.dose.channel
      if (!channel || state.mode === 'erase') return state
      const meta = stageMeta[state.readingStage]
      const progress = Math.min(1, state.doseProgress + DOSE_TICK_MS / meta.duration)
      const targets = doseTargets(state.barcode, state.cyclePlan)
      const target = channel === 'hp10' ? targets.hp10Msv : targets.hp007Msv
      const value = round3(target * easeOutCubic(progress))
      return {
        ...state,
        doseProgress: progress,
        dose: {
          ...state.dose,
          [channel === 'hp10' ? 'hp10Msv' : 'hp007Msv']: value,
        },
      }
    }

    case 'CLEAR_RECENT':
      return { ...state, recentResults: [] }

    case 'APPLY_SCENARIO':
      return applyScenario(state, action.scenario)

    case 'OPEN_LOGIN':
      return { ...state, loginOpen: true, loginArea: action.area }
    case 'CLOSE_LOGIN':
      return { ...state, loginOpen: false }
    case 'LOGIN_SUCCESS':
      return { ...state, adminUnlocked: true, loginOpen: false }
    case 'OPEN_ABOUT':
      return { ...state, aboutOpen: true }
    case 'CLOSE_ABOUT':
      return { ...state, aboutOpen: false }
    case 'BACKEND_READY':
      return {
        ...state,
        backendReady: true,
        backendMode: action.status.mode,
        backendScenario: action.status.scenario,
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
            }
          : {}),
      }
    case 'BACKEND_STAGE':
      return {
        ...state,
        readingStage: action.stage,
        barcode: action.barcode ?? state.barcode,
        pinned: true,
        stopNotice: action.interrupted ?? state.stopNotice,
      }
    case 'BACKEND_SAMPLE':
      return {
        ...state,
        readingStage: action.stage,
        pinned: true,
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
        readingStage: action.stage,
        pinned: true,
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
    case 'BACKEND_MODE_CHANGED':
      return {
        ...state,
        backendMode: action.mode,
        backendError: null,
        connection: 'disconnected',
        readingStage: 'idle',
      }
    case 'BACKEND_SCENARIO_CHANGED':
      return { ...state, backendScenario: action.scenario }
    case 'CHANGE_BACKEND_MODE':
      return state
    case 'CHANGE_BACKEND_SCENARIO':
      return state
    default:
      return state
  }
}

function applyScenario(state: AppState, scenario: ScenarioId): AppState {
  const base: AppState = {
    ...state,
    scenarioId: scenario,
    pinned: true,
    stopNotice: false,
  }
  const demoBarcode = state.barcode || barcodeFixtures[1]

  switch (scenario) {
    case 'operacao-normal':
      return {
        ...base,
        pinned: false,
        connection: 'connected',
        readingStage: 'idle',
        resultsVariant: 'filled',
        autotestOutcome: 'success',
        barcode: '',
        dose: { hp10Msv: null, hp007Msv: null, channel: null },
      }
    case 'desconectado':
      return {
        ...base,
        connection: 'disconnected',
        readingStage: 'idle',
        barcode: '',
        dose: { hp10Msv: null, hp007Msv: null, channel: null },
      }
    case 'conectando':
      return { ...base, pinned: false, connection: 'connecting', readingStage: 'idle' }
    case 'pronto':
      return {
        ...base,
        connection: 'connected',
        readingStage: 'idle',
        dose: { hp10Msv: null, hp007Msv: null, channel: null },
      }
    case 'lendo-codigo':
      return {
        ...base,
        connection: 'connected',
        readingStage: 'barcode',
        barcode: demoBarcode,
        dose: { hp10Msv: null, hp007Msv: null, channel: null },
      }
    case 'lendo-hp10':
      return {
        ...base,
        connection: 'connected',
        readingStage: 'reading-hp10',
        barcode: demoBarcode,
        cyclePlan: 'erase',
        dose: { hp10Msv: 1.24, hp007Msv: null, channel: 'hp10' },
      }
    case 'lendo-hp007':
      return {
        ...base,
        connection: 'connected',
        readingStage: 'reading-hp007',
        barcode: demoBarcode,
        cyclePlan: 'erase',
        dose: { hp10Msv: 2.42, hp007Msv: 1.35, channel: 'hp007' },
      }
    case 'zerando':
      return {
        ...base,
        connection: 'connected',
        readingStage: 'erasing',
        barcode: demoBarcode,
        cyclePlan: 'erase',
        dose: { hp10Msv: 2.42, hp007Msv: 2.78, channel: null },
      }
    case 'concluido-pronto':
      return {
        ...base,
        connection: 'connected',
        readingStage: 'completed-ready',
        barcode: demoBarcode,
        cyclePlan: 'ready',
        dose: { hp10Msv: 0.004, hp007Msv: 0.005, channel: null },
      }
    case 'concluido-zerar':
      return {
        ...base,
        connection: 'connected',
        readingStage: 'completed-erase',
        barcode: demoBarcode,
        cyclePlan: 'erase',
        dose: { hp10Msv: 3.26, hp007Msv: 3.88, channel: null },
      }
    case 'parada':
      return {
        ...base,
        connection: 'connected',
        readingStage: 'stopping',
        barcode: demoBarcode,
        stopNotice: true,
        dose: { hp10Msv: 1.02, hp007Msv: null, channel: null },
      }
    case 'falha-mecanica':
      return {
        ...base,
        connection: 'connected',
        readingStage: 'mechanical-error',
        barcode: demoBarcode,
        dose: { hp10Msv: null, hp007Msv: null, channel: null },
      }
    case 'timeout':
      return {
        ...base,
        connection: 'connected',
        readingStage: 'timeout',
        barcode: demoBarcode,
        dose: { hp10Msv: 0.88, hp007Msv: null, channel: null },
      }
    case 'resultados-preenchidos':
      return { ...base, resultsVariant: 'filled' }
    case 'resultados-vazios':
      return { ...base, resultsVariant: 'empty' }
    case 'autoteste-aprovado':
      return { ...base, autotestOutcome: 'success' }
    case 'autoteste-atencao':
      return { ...base, autotestOutcome: 'warning' }
    case 'autoteste-falha':
      return { ...base, autotestOutcome: 'failure' }
    default:
      return base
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
  const hasBackend = Boolean(window.electronAPI?.backend)

  const dispatch = useCallback<React.Dispatch<Action>>((action) => {
    const backend = window.electronAPI?.backend
    if (!backend) {
      rawDispatch(action)
      return
    }

    const reportError = (error: unknown) => {
      rawDispatch({
        type: 'BACKEND_ERROR',
        message: error instanceof Error ? error.message : String(error),
      })
    }

    switch (action.type) {
      case 'CONNECT':
        rawDispatch(action)
        void backend.setMode(stateRef.current.backendMode)
          .then(async () => {
            if (stateRef.current.backendMode === 'demo') {
              return backend.connect({ seed: 3001 })
            }
            if (action.port) {
              return backend.connect({ port: action.port, baud: action.baud ?? 115200 })
            }
            const ports = await backend.listPorts()
            const firstPort = ports.items[0]?.device
            if (!firstPort) throw new Error('Nenhuma porta serial foi encontrada.')
            return backend.connect({ port: firstPort, baud: action.baud ?? 115200 })
          })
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
          })
          .catch(reportError)
        return
      case 'STOP_CYCLE':
        rawDispatch(action)
        void backend.stopCycle().catch(reportError)
        return
      case 'RESET_TO_IDLE':
        rawDispatch(action)
        void backend.stopCycle().catch(reportError)
        return
      case 'CHANGE_BACKEND_MODE':
        void backend
          .setMode(action.mode)
          .then(() => rawDispatch({ type: 'BACKEND_MODE_CHANGED', mode: action.mode }))
          .catch(reportError)
        return
      case 'CHANGE_BACKEND_SCENARIO':
        void backend
          .setScenario(action.scenario)
          .then(() =>
            rawDispatch({
              type: 'BACKEND_SCENARIO_CHANGED',
              scenario: action.scenario,
            }),
          )
          .catch(reportError)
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
          })
          break
        }
        case 'fault.raised':
          rawDispatch({
            type: 'BACKEND_STAGE',
            stage: String(data.stage ?? 'timeout') as ReadingStage,
          })
          break
        case 'system.mode_changed':
          rawDispatch({
            type: 'BACKEND_MODE_CHANGED',
            mode: String(data.mode) as BackendMode,
          })
          break
        case 'demo.scenario_changed':
          rawDispatch({
            type: 'BACKEND_SCENARIO_CHANGED',
            scenario: String(data.scenario),
          })
          break
      }
    }

    const unsubscribe = backendApi.onEvent(handleEvent)
    void backendApi.getStatus()
      .then((status) => rawDispatch({ type: 'BACKEND_READY', status }))
      .catch(() => {
        /* O evento backend.ready fará uma nova tentativa após a inicialização. */
      })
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

  // Simulação: conexão.
  useEffect(() => {
    if (hasBackend) return
    if (state.connection !== 'connecting' || state.pinned) return
    const timer = window.setTimeout(() => dispatch({ type: 'CONNECTION_READY' }), 1800)
    return () => window.clearTimeout(timer)
  }, [state.connection, state.pinned, hasBackend])

  // Simulação: avanço dos estágios transitórios do ciclo de leitura.
  useEffect(() => {
    if (hasBackend) return
    const meta = stageMeta[state.readingStage]
    if (!meta.transient || state.pinned || state.connection !== 'connected') return
    const timer = window.setTimeout(() => dispatch({ type: 'ADVANCE' }), meta.duration)
    return () => window.clearTimeout(timer)
  }, [state.readingStage, state.pinned, state.connection, hasBackend])

  // Simulação: contagem da dose em tempo real durante a medição.
  useEffect(() => {
    if (hasBackend) return
    const measuring = state.readingStage === 'reading-hp10' || state.readingStage === 'reading-hp007'
    if (!measuring || state.pinned || state.mode === 'erase') return
    const interval = window.setInterval(() => dispatch({ type: 'TICK_DOSE' }), DOSE_TICK_MS)
    return () => window.clearInterval(interval)
  }, [state.readingStage, state.pinned, state.mode, hasBackend])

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

export function useThemeActions() {
  const dispatch = useAppDispatch()
  return useCallback(
    () => dispatch({ type: 'SET_THEME', theme: document.documentElement.dataset.theme === 'dark' ? 'light' : 'dark' }),
    [dispatch],
  )
}
