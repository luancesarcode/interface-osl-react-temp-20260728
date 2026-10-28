import { useEffect, useMemo, useState } from 'react'
import { getBackendClient } from './backendClient'

const PORT_STORAGE_KEY = 'osl-serial-port'
const BAUD_STORAGE_KEY = 'osl-serial-baud'
const DEFAULT_PORT = 'COM7'
const DEFAULT_BAUD = '115200'

function readPreference(key: string, fallback: string): string {
  try {
    return window.localStorage.getItem(key) || fallback
  } catch {
    return fallback
  }
}

function savePreference(key: string, value: string): void {
  try {
    window.localStorage.setItem(key, value)
  } catch {
    // A sessão continua com o valor em memória.
  }
}

export function useSerialConnection() {
  const backend = getBackendClient()
  const [port, setPortState] = useState(() =>
    readPreference(PORT_STORAGE_KEY, DEFAULT_PORT),
  )
  const [baud, setBaudState] = useState(() =>
    readPreference(BAUD_STORAGE_KEY, DEFAULT_BAUD),
  )
  const [detectedPorts, setDetectedPorts] = useState<string[]>([])

  useEffect(() => {
    if (!backend) return
    let cancelled = false
    void backend.listPorts().then((result) => {
      if (cancelled) return
      const devices = result.items.map((item) => item.device)
      setDetectedPorts(devices)
      setPortState((current) => {
        if (devices.includes(current)) return current
        const next = devices.includes(DEFAULT_PORT)
          ? DEFAULT_PORT
          : devices[0] ?? current
        savePreference(PORT_STORAGE_KEY, next)
        return next
      })
    })
    return () => {
      cancelled = true
    }
  }, [backend])

  const ports = useMemo(
    () => Array.from(new Set([port, ...detectedPorts])),
    [detectedPorts, port],
  )

  function setPort(value: string) {
    setPortState(value)
    savePreference(PORT_STORAGE_KEY, value)
  }

  function setBaud(value: string) {
    setBaudState(value)
    savePreference(BAUD_STORAGE_KEY, value)
  }

  return {
    port,
    ports,
    setPort,
    baud,
    setBaud,
    options: { port, baud: Number(baud) },
  }
}
