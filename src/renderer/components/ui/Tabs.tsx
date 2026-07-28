import { useRef, type KeyboardEvent, type ReactNode } from 'react'
import { cn } from '@/lib/utils'

export interface TabItem<T extends string> {
  value: T
  label: string
  icon?: ReactNode
  badge?: ReactNode
}

export function Tabs<T extends string>({
  label,
  value,
  onChange,
  items,
  className,
}: {
  label: string
  value: T
  onChange: (value: T) => void
  items: TabItem<T>[]
  className?: string
}) {
  const refs = useRef<(HTMLButtonElement | null)[]>([])

  function onKeyDown(event: KeyboardEvent, index: number) {
    const last = items.length - 1
    let next: number | null = null
    if (event.key === 'ArrowRight') next = index === last ? 0 : index + 1
    if (event.key === 'ArrowLeft') next = index === 0 ? last : index - 1
    if (event.key === 'Home') next = 0
    if (event.key === 'End') next = last
    if (next !== null) {
      event.preventDefault()
      onChange(items[next].value)
      refs.current[next]?.focus()
    }
  }

  return (
    <div role="tablist" aria-label={label} className={cn('flex items-center gap-1', className)}>
      {items.map((item, index) => {
        const selected = item.value === value
        return (
          <button
            key={item.value}
            ref={(el) => {
              refs.current[index] = el
            }}
            role="tab"
            aria-selected={selected}
            tabIndex={selected ? 0 : -1}
            onClick={() => onChange(item.value)}
            onKeyDown={(event) => onKeyDown(event, index)}
            className={cn(
              'relative inline-flex h-10 items-center gap-2 rounded-t-xl px-4 text-sm font-medium whitespace-nowrap transition-colors duration-200',
              selected ? 'text-ink' : 'text-ink-muted hover:text-ink',
            )}
          >
            {item.icon}
            {item.label}
            {item.badge}
            <span
              aria-hidden
              className={cn(
                'absolute inset-x-3 bottom-0 h-0.5 rounded-full transition-opacity duration-200',
                selected ? 'bg-accent opacity-100' : 'opacity-0',
              )}
            />
          </button>
        )
      })}
    </div>
  )
}
