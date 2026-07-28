import { useId, useRef, type KeyboardEvent } from 'react'
import { formatNumber } from '@/lib/format'
import { cn } from '@/lib/utils'

/** Slider com unidade e valor atual sempre visíveis. */
export function SliderField({
  label,
  value,
  min,
  max,
  step,
  unit,
  onChange,
  className,
}: {
  label: string
  value: number
  min: number
  max: number
  step: number
  unit: string
  onChange: (value: number) => void
  className?: string
}) {
  const id = useId()
  return (
    <div className={cn('flex flex-col gap-2', className)}>
      <div className="flex items-baseline justify-between gap-3">
        <label htmlFor={id} className="text-[13px] font-medium text-ink">
          {label}
        </label>
        <output
          htmlFor={id}
          className="tnum rounded-lg bg-accent-soft px-2 py-0.5 text-[13px] font-semibold text-accent-strong"
        >
          {formatNumber(value)} {unit}
        </output>
      </div>
      <input
        id={id}
        type="range"
        min={min}
        max={max}
        step={step}
        value={value}
        onChange={(event) => onChange(Number(event.target.value))}
        className="h-2 w-full cursor-pointer accent-(--accent-strong)"
        aria-valuetext={`${formatNumber(value)} ${unit}`}
      />
      <div className="tnum flex justify-between text-[11px] text-ink-muted" aria-hidden>
        <span>
          {formatNumber(min)} {unit}
        </span>
        <span>
          {formatNumber(max)} {unit}
        </span>
      </div>
    </div>
  )
}

/** Stepper discreto de níveis (ex.: 1 a 4 para ganho PMT e potência dos LEDs). */
export function StepperField({
  label,
  value,
  min = 1,
  max = 4,
  onChange,
  hint,
  className,
}: {
  label: string
  value: number
  min?: number
  max?: number
  onChange: (value: number) => void
  hint?: string
  className?: string
}) {
  const labelId = useId()
  const refs = useRef<(HTMLButtonElement | null)[]>([])
  const levels = Array.from({ length: max - min + 1 }, (_, i) => min + i)

  function onKeyDown(event: KeyboardEvent, index: number) {
    const last = levels.length - 1
    let next: number | null = null
    if (event.key === 'ArrowRight' || event.key === 'ArrowDown') next = index === last ? 0 : index + 1
    if (event.key === 'ArrowLeft' || event.key === 'ArrowUp') next = index === 0 ? last : index - 1
    if (event.key === 'Home') next = 0
    if (event.key === 'End') next = last
    if (next !== null) {
      event.preventDefault()
      onChange(levels[next])
      refs.current[next]?.focus()
    }
  }

  return (
    <div className={cn('flex flex-col gap-2', className)}>
      <div className="flex items-baseline justify-between gap-3">
        <span id={labelId} className="text-[13px] font-medium text-ink">
          {label}
        </span>
        <output className="tnum rounded-lg bg-accent-soft px-2 py-0.5 text-[13px] font-semibold text-accent-strong">
          {value}
        </output>
      </div>
      <div role="radiogroup" aria-labelledby={labelId} className="grid grid-cols-4 gap-1.5">
        {levels.map((level, index) => {
          const selected = level === value
          return (
            <button
              key={level}
              ref={(element) => {
                refs.current[index] = element
              }}
              type="button"
              role="radio"
              aria-checked={selected}
              tabIndex={selected ? 0 : -1}
              onClick={() => onChange(level)}
              onKeyDown={(event) => onKeyDown(event, index)}
              className={cn(
                'tnum flex h-10 items-center justify-center rounded-xl border text-sm font-semibold transition-[background-color,border-color,color] duration-200',
                selected
                  ? 'border-transparent bg-accent-strong text-white'
                  : 'border-stroke-subtle bg-solid text-ink-muted hover:border-ink/25 hover:text-ink',
              )}
            >
              {level}
            </button>
          )
        })}
      </div>
      {hint ? <p className="text-xs text-ink-muted">{hint}</p> : null}
    </div>
  )
}
