import { useEffect, useId, useRef, useState, type KeyboardEvent } from 'react'
import { Check, ChevronDown, Copy, Globe2, Minus, Square, X } from 'lucide-react'
import { useAppDispatch, useAppState } from '@/app/store'
import { t } from '@/content/i18n'
import { cn } from '@/lib/utils'
import type { Language } from '@/types/ui'

function LanguageSelector() {
  const { language } = useAppState()
  const dispatch = useAppDispatch()
  const [open, setOpen] = useState(false)
  const menuId = useId()
  const containerRef = useRef<HTMLDivElement>(null)
  const triggerRef = useRef<HTMLButtonElement>(null)
  const optionRefs = useRef<(HTMLButtonElement | null)[]>([])
  const languages: Array<{ value: Language; code: string; label: string }> = [
    { value: 'pt-BR', code: 'PT', label: t.language.portuguese },
    { value: 'en-US', code: 'EN', label: t.language.english },
    { value: 'es-ES', code: 'ES', label: t.language.spanish },
  ]
  const selected = languages.find((item) => item.value === language) ?? languages[0]

  useEffect(() => {
    if (!open) return

    function closeOnOutsideClick(event: PointerEvent) {
      if (!containerRef.current?.contains(event.target as Node)) setOpen(false)
    }

    document.addEventListener('pointerdown', closeOnOutsideClick)
    return () => document.removeEventListener('pointerdown', closeOnOutsideClick)
  }, [open])

  function openAndFocusSelected() {
    setOpen(true)
    window.requestAnimationFrame(() => {
      const selectedIndex = languages.findIndex((item) => item.value === language)
      optionRefs.current[selectedIndex]?.focus()
    })
  }

  function selectLanguage(nextLanguage: Language) {
    dispatch({ type: 'SET_LANGUAGE', language: nextLanguage })
    setOpen(false)
    triggerRef.current?.focus()
  }

  function handleOptionKeyDown(event: KeyboardEvent<HTMLButtonElement>, index: number) {
    const lastIndex = languages.length - 1
    let nextIndex: number | null = null

    if (event.key === 'ArrowDown') nextIndex = index === lastIndex ? 0 : index + 1
    if (event.key === 'ArrowUp') nextIndex = index === 0 ? lastIndex : index - 1
    if (event.key === 'Home') nextIndex = 0
    if (event.key === 'End') nextIndex = lastIndex

    if (nextIndex !== null) {
      event.preventDefault()
      optionRefs.current[nextIndex]?.focus()
    }

    if (event.key === 'Escape') {
      event.preventDefault()
      setOpen(false)
      triggerRef.current?.focus()
    }
  }

  return (
    <div ref={containerRef} className="relative mr-1">
      <button
        ref={triggerRef}
        type="button"
        aria-label={t.language.label}
        aria-haspopup="listbox"
        aria-expanded={open}
        aria-controls={open ? menuId : undefined}
        title={t.language.label}
        onClick={() => (open ? setOpen(false) : openAndFocusSelected())}
        onKeyDown={(event) => {
          if (!open && (event.key === 'ArrowDown' || event.key === 'ArrowUp')) {
            event.preventDefault()
            openAndFocusSelected()
          }
        }}
        className={cn(
          'flex h-8 min-w-[116px] items-center gap-2 rounded-lg border px-2.5 text-xs font-medium',
          'transition-[background-color,border-color,color,box-shadow] duration-150',
          'border-stroke-subtle bg-solid/70 text-ink hover:border-ink/20 hover:bg-solid',
          'focus-visible:border-accent focus-visible:ring-2 focus-visible:ring-accent/20 focus-visible:outline-none',
          open && 'border-accent bg-solid ring-2 ring-accent/15',
        )}
      >
        <Globe2 className="size-3.5 shrink-0 text-accent-strong" aria-hidden />
        <span className="min-w-0 flex-1 truncate text-left">{selected.label}</span>
        <ChevronDown
          className={cn(
            'size-3.5 shrink-0 text-ink-muted transition-transform duration-150',
            open && 'rotate-180',
          )}
          aria-hidden
        />
      </button>

      {open ? (
        <div
          id={menuId}
          role="listbox"
          aria-label={t.language.label}
          className="surface-glass-strong absolute top-[calc(100%+6px)] right-0 z-50 w-44 animate-rise rounded-xl border border-stroke-subtle p-1.5 shadow-(--shadow-overlay)"
        >
          {languages.map((item, index) => {
            const isSelected = item.value === language
            return (
              <button
                key={item.value}
                ref={(element) => {
                  optionRefs.current[index] = element
                }}
                type="button"
                role="option"
                aria-selected={isSelected}
                onClick={() => selectLanguage(item.value)}
                onKeyDown={(event) => handleOptionKeyDown(event, index)}
                className={cn(
                  'flex w-full items-center gap-2.5 rounded-lg px-2.5 py-2 text-left text-xs',
                  'transition-colors duration-100 focus-visible:outline-none',
                  isSelected
                    ? 'bg-accent-soft font-semibold text-accent-strong'
                    : 'text-ink hover:bg-ink/7 focus-visible:bg-ink/7',
                )}
              >
                <span
                  className={cn(
                    'flex h-5 min-w-7 items-center justify-center rounded-md text-[10px] font-bold tracking-wide',
                    isSelected ? 'bg-accent-strong text-white' : 'bg-solid-subtle text-ink-muted',
                  )}
                  aria-hidden
                >
                  {item.code}
                </span>
                <span className="min-w-0 flex-1 truncate">{item.label}</span>
                <Check
                  className={cn('size-3.5 shrink-0', !isSelected && 'invisible')}
                  aria-hidden
                />
              </button>
            )
          })}
        </div>
      ) : null}
    </div>
  )
}

/** Barra de título personalizada (controles visuais da própria janela). */
export function TitleBar() {
  const [maximized, setMaximized] = useState(false)
  const controls = window.electronAPI?.windowControls

  useEffect(() => {
    return controls?.onMaximizedChange(setMaximized)
  }, [controls])

  return (
    <header className="titlebar-drag relative z-40 flex h-11 shrink-0 items-center gap-2.5 border-b border-stroke-subtle bg-glass px-3 select-none">
      <img
        src="./imagens/OSLmeter_32x29.png"
        alt=""
        className="size-5 object-contain"
        draggable={false}
      />
      <p className="text-[13px] font-semibold tracking-tight text-ink">
        {t.app.product}
        <span className="ml-2 font-normal text-ink-muted">{t.app.vendor}</span>
      </p>
      <span className="ml-1 rounded-full bg-accent-soft px-2 py-0.5 text-[11px] font-medium text-accent-strong">
        {t.app.demoMode}
      </span>

      <div className="titlebar-no-drag ml-auto flex items-center gap-1">
        <LanguageSelector />
        <button
          aria-label={t.app.minimizeWindow}
          disabled={!controls}
          title={!controls ? t.app.electronOnly : undefined}
          onClick={() => controls?.minimize()}
          className="flex size-8 items-center justify-center rounded-lg text-ink-muted transition-colors duration-200 hover:bg-ink/10 hover:text-ink disabled:cursor-not-allowed disabled:opacity-35"
        >
          <Minus className="size-4" aria-hidden />
        </button>
        <button
          aria-label={maximized ? t.app.restoreWindow : t.app.maximizeWindow}
          disabled={!controls}
          title={!controls ? t.app.electronOnly : undefined}
          onClick={() => controls?.toggleMaximize()}
          className="flex size-8 items-center justify-center rounded-lg text-ink-muted transition-colors duration-200 hover:bg-ink/10 hover:text-ink disabled:cursor-not-allowed disabled:opacity-35"
        >
          {maximized ? (
            <Copy className="size-3.5" aria-hidden />
          ) : (
            <Square className="size-3.5" aria-hidden />
          )}
        </button>
        <button
          aria-label={t.app.closeWindow}
          disabled={!controls}
          title={!controls ? t.app.electronOnly : undefined}
          onClick={() => controls?.close()}
          className="flex size-8 items-center justify-center rounded-lg text-ink-muted transition-colors duration-200 hover:bg-danger-strong hover:text-white disabled:cursor-not-allowed disabled:opacity-35"
        >
          <X className="size-4" aria-hidden />
        </button>
      </div>
    </header>
  )
}
