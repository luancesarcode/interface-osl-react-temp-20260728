import type { Language } from '@/types/ui'
import { enUS } from './en-US'
import { esES } from './es-ES'
import { ptBR, type Messages } from './pt-BR'

const LANGUAGE_STORAGE_KEY = 'osl-language'

const catalogs: Record<Language, Messages> = {
  'pt-BR': ptBR,
  'en-US': enUS,
  'es-ES': esES,
}

function isLanguage(value: string | null): value is Language {
  return value === 'pt-BR' || value === 'en-US' || value === 'es-ES'
}

function readStoredLanguage(): Language {
  try {
    const saved = window.localStorage.getItem(LANGUAGE_STORAGE_KEY)
    if (isLanguage(saved)) return saved
  } catch {
    // Armazenamento indisponível: usa português.
  }
  return 'pt-BR'
}

let activeLanguage: Language = readStoredLanguage()

function valueAtPath(path: PropertyKey[]): unknown {
  let value: unknown = catalogs[activeLanguage]
  for (const key of path) {
    value = (value as Record<PropertyKey, unknown>)[key]
  }
  return value
}

function translationProxy(path: PropertyKey[] = []): unknown {
  return new Proxy(
    {},
    {
      get: (_target, property) => {
        const nextPath = [...path, property]
        const value = valueAtPath(nextPath)
        return typeof value === 'object' && value !== null ? translationProxy(nextPath) : value
      },
    },
  )
}

/**
 * Proxy estável usado pelos componentes. Cada acesso resolve o texto no
 * catálogo ativo, permitindo manter a API existente (`t.reading.title`).
 */
export const t = translationProxy() as Messages

export function getActiveLanguage(): Language {
  return activeLanguage
}

export function setActiveLanguage(language: Language): void {
  activeLanguage = language
}

export function persistLanguage(language: Language): void {
  try {
    window.localStorage.setItem(LANGUAGE_STORAGE_KEY, language)
  } catch {
    // Preferência não pôde ser persistida; a sessão continua funcionando.
  }
}
