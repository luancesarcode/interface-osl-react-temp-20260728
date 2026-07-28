/*
 * Fixtures centralizadas — dados realistas e claramente fictícios.
 * Nenhum dado vem de hardware, banco de dados ou arquivos.
 */
import type {
  BackgroundRecord,
  ConsoleLine,
  DiagnosticResult,
  DoseRecord,
  Dosimeter,
  ProtocolCommand,
  Reader,
} from '@/types/ui'
import {
  calculateDoseValues,
  DEFAULT_BASELINE_COUNTS,
  determineReadingStatus,
} from '@/lib/dose'
import { t } from '@/content/i18n'

const BASE = new Date('2026-07-22T14:30:00')

function at(daysBack: number, hour: number, minute: number): string {
  const d = new Date(BASE)
  d.setDate(d.getDate() - daysBack)
  d.setHours(hour, minute, 0, 0)
  return d.toISOString()
}

function day(daysBack: number): string {
  const d = new Date(BASE)
  d.setDate(d.getDate() - daysBack)
  return d.toISOString().slice(0, 10)
}

/* ---------------------------------- Dosímetros --------------------------------- */

export const dosimeterFixtures: Dosimeter[] = [
  { id: '1000002345', eccHp10: 1.0234, eccHp007: 0.9871, beginDate: day(210), endDate: day(20), active: true },
  { id: '1000002346', eccHp10: 0.9642, eccHp007: 1.0155, beginDate: day(210), endDate: day(20), active: true },
  { id: '1000002347', eccHp10: 1.0518, eccHp007: 1.0402, beginDate: day(180), endDate: day(-150), active: true },
  { id: '1000002348', eccHp10: 0.9927, eccHp007: 0.9714, beginDate: day(180), endDate: day(25), active: true },
  { id: '1000002349', eccHp10: 1.0061, eccHp007: 1.0088, beginDate: day(150), endDate: day(30), active: true },
  { id: '1000002350', eccHp10: 1.0875, eccHp007: 1.0601, beginDate: day(150), endDate: day(30), active: true },
  { id: '1000002351', eccHp10: 0.9413, eccHp007: 0.9527, beginDate: day(120), endDate: day(45), active: true },
  { id: '1000002352', eccHp10: 1.0149, eccHp007: 1.0263, beginDate: day(120), endDate: day(45), active: true },
  { id: '1000002353', eccHp10: 1.0302, eccHp007: 0.9994, beginDate: day(90), endDate: day(60), active: true },
  { id: '1000002354', eccHp10: 0.9788, eccHp007: 1.0039, beginDate: day(90), endDate: day(60), active: true },
  { id: '1000002289', eccHp10: 1.0417, eccHp007: 1.0722, beginDate: day(400), endDate: day(220), active: false },
  { id: '1000002290', eccHp10: 0.9556, eccHp007: 0.9348, beginDate: day(400), endDate: day(220), active: false },
]

/* ----------------------------------- Leitoras ---------------------------------- */

export const readerFixtures: Reader[] = [
  { id: '3001A01', rcf: 0.0000168, active: true, beginDate: day(400), endDate: day(-365) },
  { id: '3001A02', rcf: 0.0000171, active: true, beginDate: day(300), endDate: day(-365) },
  { id: '3001A03', rcf: 0.0000159, active: false, beginDate: day(700), endDate: day(400) },
]

const DEFAULT_READER_ID = '3001A01'

function doseFixture(
  id: string,
  time: string,
  dosimeterId: string,
  hp10Counts: number,
  hp007Counts: number,
): DoseRecord {
  const dosimeter = dosimeterFixtures.find((item) => item.id === dosimeterId)
  const reader = readerFixtures.find((item) => item.id === DEFAULT_READER_ID)
  if (!dosimeter || !reader) throw new Error('Fixture de dose referencia cadastro inexistente')

  const counts = { hp10Counts, hp007Counts }
  const snapshot = {
    baselineHp10Counts: DEFAULT_BASELINE_COUNTS,
    baselineHp007Counts: DEFAULT_BASELINE_COUNTS,
    eccHp10: dosimeter.eccHp10,
    eccHp007: dosimeter.eccHp007,
    readerRcf: reader.rcf,
  }

  return {
    id,
    time,
    dosimeterId,
    readerId: reader.id,
    ...counts,
    ...snapshot,
    ...calculateDoseValues(counts, snapshot),
    status: determineReadingStatus(
      counts,
      snapshot.baselineHp10Counts,
      snapshot.baselineHp007Counts,
    ),
  }
}

function backgroundFixture(
  id: string,
  time: string,
  dosimeterId: string,
  hp10Counts: number,
  hp007Counts: number,
): BackgroundRecord {
  const counts = { hp10Counts, hp007Counts }
  const status = determineReadingStatus(
    counts,
    DEFAULT_BASELINE_COUNTS,
    DEFAULT_BASELINE_COUNTS,
  )
  if (status !== 'Ready to Use') {
    throw new Error('Fixture de background ultrapassa o limite de zeramento')
  }

  return {
    id,
    time,
    dosimeterId,
    readerId: DEFAULT_READER_ID,
    ...counts,
    status,
  }
}

/* ----------------------------- Leituras recentes ------------------------------- */

export const recentReadingFixtures: DoseRecord[] = [
  doseFixture('r-01', at(0, 14, 12), '1000002345', 2225, 2300),
  doseFixture('r-02', at(0, 13, 58), '1000002346', 115000, 127000),
  doseFixture('r-03', at(0, 13, 41), '1000002347', 2080, 2100),
  doseFixture('r-04', at(0, 13, 26), '1000002348', 198000, 240000),
  doseFixture('r-05', at(0, 13, 9), '1000002349', 2150, 2200),
  doseFixture('r-06', at(0, 12, 52), '1000002350', 2350, 2375),
  doseFixture('r-07', at(0, 12, 34), '1000002351', 320000, 354000),
  doseFixture('r-08', at(0, 12, 15), '1000002352', 2200, 2300),
]

/* ------------------------------ Histórico de dose ------------------------------ */

export const doseHistoryFixtures: DoseRecord[] = [
  ...recentReadingFixtures,
  doseFixture('h-09', at(0, 11, 58), '1000002353', 2250, 2350),
  doseFixture('h-10', at(0, 11, 39), '1000002354', 2100, 2200),
  doseFixture('h-11', at(1, 16, 44), '1000002345', 2230, 2300),
  doseFixture('h-12', at(1, 16, 21), '1000002347', 150000, 160000),
  doseFixture('h-13', at(1, 15, 58), '1000002349', 2180, 2250),
  doseFixture('h-14', at(1, 15, 30), '1000002350', 2350, 2380),
  doseFixture('h-15', at(2, 14, 47), '1000002351', 310000, 340000),
  doseFixture('h-16', at(2, 14, 22), '1000002352', 2250, 2350),
  doseFixture('h-17', at(3, 10, 15), '1000002346', 102000, 110000),
  doseFixture('h-18', at(3, 9, 52), '1000002348', 2350, 2360),
  doseFixture('h-19', at(5, 15, 11), '1000002353', 2300, 2350),
  doseFixture('h-20', at(5, 14, 48), '1000002354', 2100, 2150),
  doseFixture('h-21', at(7, 11, 5), '1000002345', 2280, 2350),
  doseFixture('h-22', at(8, 16, 37), '1000002347', 2150, 2250),
  doseFixture('h-23', at(9, 15, 59), '1000002349', 370000, 420000),
  doseFixture('h-24', at(12, 10, 41), '1000002350', 2350, 2390),
  doseFixture('h-25', at(14, 9, 26), '1000002351', 2200, 2300),
  doseFixture('h-26', at(17, 15, 12), '1000002352', 72000, 77000),
]

/* --------------------------- Histórico de background --------------------------- */

export const backgroundFixtures: BackgroundRecord[] = [
  backgroundFixture('b-01', at(0, 8, 2), '1000002345', 1980, 2010),
  backgroundFixture('b-02', at(0, 8, 3), '1000002346', 2050, 2080),
  backgroundFixture('b-03', at(1, 8, 5), '1000002347', 1920, 1960),
  backgroundFixture('b-04', at(1, 8, 6), '1000002348', 2120, 2150),
  backgroundFixture('b-05', at(2, 8, 1), '1000002349', 2000, 2060),
  backgroundFixture('b-06', at(3, 8, 4), '1000002350', 2070, 1990),
  backgroundFixture('b-07', at(5, 8, 2), '1000002351', 1950, 1980),
  backgroundFixture('b-08', at(7, 8, 6), '1000002352', 2040, 2090),
  backgroundFixture('b-09', at(9, 8, 3), '1000002353', 1970, 2000),
  backgroundFixture('b-10', at(12, 8, 5), '1000002354', 2100, 2140),
  backgroundFixture('b-11', at(14, 8, 1), '1000002345', 1960, 2020),
  backgroundFixture('b-12', at(17, 8, 4), '1000002346', 1990, 2050),
]

/* --------------------------------- Autoteste ----------------------------------- */

export function pendingDiagnosticFixtures(): DiagnosticResult[] {
  return [
    { key: 'pmt', name: t.autotest.tests.pmtVoltage, value: null, unit: 'mV', reference: t.autotest.references.pmtVoltage, status: 'pending' },
    { key: 'read-led', name: t.autotest.tests.readLedCurrent, value: null, unit: 'mA', reference: t.autotest.references.readLedCurrent, status: 'pending' },
    { key: 'erase-led', name: t.autotest.tests.eraseLedCurrent, value: null, unit: 'mA', reference: t.autotest.references.eraseLedCurrent, status: 'pending' },
    { key: 'ref-light', name: t.autotest.tests.refLightIntegral, value: null, unit: 'integral', reference: t.autotest.references.refLightIntegral, status: 'pending' },
    { key: 'motors', name: t.autotest.tests.motorStatus, value: null, unit: '', reference: t.autotest.references.motorStatus, status: 'pending' },
  ]
}

export function diagnosticOutcomeFixtures(): Record<
  'success' | 'warning' | 'failure',
  DiagnosticResult[]
> {
  const names = {
    pmt: t.autotest.tests.pmtVoltage,
    readLed: t.autotest.tests.readLedCurrent,
    eraseLed: t.autotest.tests.eraseLedCurrent,
    refLight: t.autotest.tests.refLightIntegral,
    motors: t.autotest.tests.motorStatus,
  }
  const references = {
    pmt: t.autotest.references.pmtVoltage,
    readLed: t.autotest.references.readLedCurrent,
    eraseLed: t.autotest.references.eraseLedCurrent,
    refLight: t.autotest.references.refLightIntegral,
    motors: t.autotest.references.motorStatus,
  }

  return {
    success: [
      { key: 'pmt', name: names.pmt, value: 1032, unit: 'mV', reference: references.pmt, status: 'ok' },
      { key: 'read-led', name: names.readLed, value: 897, unit: 'mA', reference: references.readLed, status: 'ok' },
      { key: 'erase-led', name: names.eraseLed, value: 905, unit: 'mA', reference: references.eraseLed, status: 'ok' },
      { key: 'ref-light', name: names.refLight, value: 12087, unit: 'integral', reference: references.refLight, status: 'ok' },
      { key: 'motors', name: names.motors, value: null, unit: '', reference: references.motors, status: 'ok', note: t.autotest.motorsOk },
    ],
    warning: [
      { key: 'pmt', name: names.pmt, value: 1011, unit: 'mV', reference: references.pmt, status: 'ok' },
      { key: 'read-led', name: names.readLed, value: 856, unit: 'mA', reference: references.readLed, status: 'warning', note: t.autotest.noteWarning },
      { key: 'erase-led', name: names.eraseLed, value: 894, unit: 'mA', reference: references.eraseLed, status: 'ok' },
      { key: 'ref-light', name: names.refLight, value: 11432, unit: 'integral', reference: references.refLight, status: 'ok' },
      { key: 'motors', name: names.motors, value: null, unit: '', reference: references.motors, status: 'ok', note: t.autotest.motorsOk },
    ],
    failure: [
      { key: 'pmt', name: names.pmt, value: 812, unit: 'mV', reference: references.pmt, status: 'fail', note: t.autotest.noteFail },
      { key: 'read-led', name: names.readLed, value: 902, unit: 'mA', reference: references.readLed, status: 'ok' },
      { key: 'erase-led', name: names.eraseLed, value: 388, unit: 'mA', reference: references.eraseLed, status: 'fail', note: t.autotest.noteFail },
      { key: 'ref-light', name: names.refLight, value: 10214, unit: 'integral', reference: references.refLight, status: 'warning', note: t.autotest.noteWarning },
      { key: 'motors', name: names.motors, value: null, unit: '', reference: references.motors, status: 'fail', note: t.autotest.motorsJammed },
    ],
  }
}

/* --------------------------- Protocolo de comunicação -------------------------- */

export function protocolCommandFixtures(): ProtocolCommand[] {
  return [
    { command: '#S1%C0001&', description: t.maintenance.commands.startProcess },
    { command: '#S1%C0010&', description: t.maintenance.commands.stopProcess },
    { command: '#S1%C0011&', description: t.maintenance.commands.startSelfTest },
    { command: '#S1%C0100&', description: t.maintenance.commands.ejectOk },
    { command: '#S1%C0101&', description: t.maintenance.commands.ejectNotOk },
    { command: '#S1%C0110&', description: t.maintenance.commands.confirmBarcode },
    { command: '#S1%C1000&', description: t.maintenance.commands.startErasing },
    { command: '#S1%C1001&', description: t.maintenance.commands.enableStartStop },
    { command: '#S1%C1010&', description: t.maintenance.commands.disableStartStop },
    { command: '#S1%M{modo}G{ganho}L{tempo}P{pot}Z{tzero}Q{potz}&', description: t.maintenance.commands.configureParameters },
  ]
}

/* --------------------------------- Console RX/TX -------------------------------- */

export function consoleLogFixtures(): ConsoleLine[] {
  const meanings = t.maintenance.meanings
  return [
    { id: 'c-01', time: '09:14:02', type: 'tx', raw: '#S1%M1G3L03000P4Z05000Q4&', meaning: meanings.configureParametersDetail },
    { id: 'c-02', time: '09:14:02', type: 'rx', raw: '#L1%R3001A01&', meaning: meanings.readerSerial },
    { id: 'c-03', time: '09:14:11', type: 'tx', raw: '#S1%C0001&', meaning: t.maintenance.commands.startProcess },
    { id: 'c-04', time: '09:14:11', type: 'rx', raw: '#L1%I0000000&', meaning: meanings.initializing },
    { id: 'c-05', time: '09:14:13', type: 'rx', raw: '#L1%I0000001&', meaning: meanings.motorsHome },
    { id: 'c-06', time: '09:14:16', type: 'rx', raw: '#L1%I0000010&', meaning: meanings.removingDosimeter },
    { id: 'c-07', time: '09:14:19', type: 'rx', raw: '#L1%I0000011&', meaning: meanings.readingBarcode },
    { id: 'c-08', time: '09:14:22', type: 'rx', raw: '#L1%I0000100&', meaning: meanings.checkingBarcode },
    { id: 'c-09', time: '09:14:24', type: 'rx', raw: '#L1%A012845&', meaning: meanings.readingHp10Timed },
    { id: 'c-10', time: '09:14:27', type: 'rx', raw: '#L1%B013910&', meaning: meanings.readingHp007Timed },
    { id: 'c-11', time: '09:14:28', type: 'rx', raw: '#L1%I0010000&', meaning: meanings.hp10Finished },
    { id: 'c-12', time: '09:14:29', type: 'rx', raw: '#L1%I0010001&', meaning: meanings.hp007Finished },
    { id: 'c-13', time: '09:14:30', type: 'rx', raw: '#L1%I0000101&', meaning: meanings.readingFinished },
    { id: 'c-14', time: '09:14:30', type: 'tx', raw: '#S1%C1000&', meaning: t.maintenance.commands.startErasing },
    { id: 'c-15', time: '09:14:31', type: 'rx', raw: '#L1%I0000110&', meaning: meanings.erasingDosimeter },
    { id: 'c-16', time: '09:14:36', type: 'rx', raw: '#L1%I0000111&', meaning: meanings.rereadingDosimeter },
    { id: 'c-17', time: '09:14:39', type: 'warn', raw: '#L1%T0000&', meaning: meanings.emptyTower },
    { id: 'c-18', time: '09:14:40', type: 'rx', raw: '#L1%I0001000&', meaning: meanings.rereadingFinished },
    { id: 'c-19', time: '09:14:41', type: 'rx', raw: '#L1%I0001001&', meaning: meanings.ejectingDosimeter },
    { id: 'c-20', time: '09:14:44', type: 'rx', raw: '#L1%I0001010&', meaning: meanings.dosimeterDiscarded },
    { id: 'c-21', time: '09:14:45', type: 'rx', raw: '#L1%I0001011&', meaning: meanings.waitingReload },
    { id: 'c-22', time: '09:15:02', type: 'tx', raw: '#S1%C0010&', meaning: t.maintenance.commands.stopProcess },
    { id: 'c-23', time: '09:15:03', type: 'rx', raw: '#L1%I0001101&', meaning: meanings.interrupted },
    { id: 'c-24', time: '09:15:10', type: 'error', raw: '#L1%I0010010&', meaning: meanings.timeout },
  ]
}

/** Interpretação local (visual) de frames recebidos, espelhando o log do legado. */
export function interpretFrame(frame: string): string {
  const meanings = t.maintenance.meanings
  const infoMatch = /^#L1%I(\d{7})&$/.exec(frame)
  if (infoMatch) {
    const table: Record<string, string> = {
      '0000000': meanings.initializing,
      '0000001': meanings.motorsHome,
      '0000010': meanings.removingDosimeter,
      '0000011': meanings.readingBarcode,
      '0000100': meanings.checkingBarcode,
      '0000101': meanings.readingFinished,
      '0000110': meanings.erasingDosimeter,
      '0000111': meanings.rereadingDosimeter,
      '0001000': meanings.rereadingFinished,
      '0001001': meanings.ejectingDosimeter,
      '0001010': meanings.dosimeterDiscarded,
      '0001011': meanings.waitingReload,
      '0001100': meanings.mechanicalFailure,
      '0001101': meanings.interrupted,
      '0001110': meanings.startReceived,
      '0001111': meanings.stopReceived,
      '0010000': meanings.hp10Finished,
      '0010001': meanings.hp007Finished,
      '0010010': meanings.timeout,
    }
    return table[infoMatch[1]] ?? meanings.unknownState
  }
  if (frame.startsWith('#L1%A')) return meanings.hp10Realtime
  if (frame.startsWith('#L1%B')) return meanings.hp007Realtime
  if (frame.startsWith('#L1%R')) return meanings.readerSerial
  if (frame.startsWith('#L1%V')) return meanings.pmtVoltage
  if (frame.startsWith('#L1%E')) return meanings.readLedCurrent
  if (frame.startsWith('#L1%F')) return meanings.eraseLedCurrent
  if (frame.startsWith('#L1%L')) return meanings.refLightIntegral
  if (frame.startsWith('#L1%M')) return meanings.motorStatus
  if (frame.startsWith('#L1%T')) return meanings.emptyTower
  if (frame.startsWith('#S1%')) return meanings.commandSent
  return meanings.unknownCommand
}

/** Respostas RX simuladas para comandos digitados no console de manutenção. */
export function simulatedReply(command: string): { raw: string; type: 'rx' | 'error' } {
  const replies: Record<string, string> = {
    '#S1%C0001&': '#L1%I0000000&',
    '#S1%C0010&': '#L1%I0001101&',
    '#S1%C0011&': '#L1%I0001110&',
    '#S1%C1000&': '#L1%I0000110&',
    '#S1%C0110&': '#L1%I0000100&',
  }
  if (replies[command]) return { raw: replies[command], type: 'rx' }
  if (/^#S1%.+&$/.test(command)) return { raw: '#L1%I0001110&', type: 'rx' }
  return { raw: '#L1%?&', type: 'error' }
}

/* ------------------------------ Parâmetros padrão ------------------------------- */

export const defaultSettings = {
  mode: 'automatic' as 'automatic' | 'calibration',
  readTimeMs: 3000,
  eraseTimeMs: 5000,
  pmtGain: 3,
  readLedPower: 4,
  eraseLedPower: 4,
  presetName: 'Setconfig',
}

export const settingsLimits = {
  readTimeMs: { min: 1000, max: 10000, step: 500 },
  eraseTimeMs: { min: 5000, max: 60000, step: 1000 },
  level: { min: 1, max: 4, step: 1 },
}

export const portFixtures = ['COM3', 'COM4', 'COM7', 'COM54', 'COM56', 'COM82']
export const baudRateFixtures = [9600, 19200, 38400, 57600, 115200]

export const barcodeFixtures = dosimeterFixtures.filter((d) => d.active).map((d) => d.id)
