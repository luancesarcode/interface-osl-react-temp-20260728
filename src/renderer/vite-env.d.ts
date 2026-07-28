/// <reference types="vite/client" />

import type { ElectronApi } from '../shared/backend-contract'

declare global {
  interface Window {
    electronAPI?: ElectronApi
  }
}

export {}

interface Window {
  electronAPI?: {
    platform: string
    /** Somente controles visuais da janela (barra de título personalizada). */
    windowControls?: {
      minimize: () => void
      toggleMaximize: () => void
      close: () => void
      onMaximizedChange: (callback: (maximized: boolean) => void) => () => void
    }
  }
}
