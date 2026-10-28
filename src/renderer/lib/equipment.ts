/*
 * Dados estáticos do equipamento usados pela interface: diagnóstico inicial,
 * tabela do protocolo serial, interpretação de frames e parâmetros padrão.
 */
import type { DiagnosticResult, ProtocolCommand } from '@/types/ui'
import { t } from '@/content/i18n'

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

export const baudRateFixtures = [9600, 19200, 38400, 57600, 115200]

