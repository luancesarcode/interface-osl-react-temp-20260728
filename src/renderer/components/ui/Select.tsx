import { forwardRef, useId, type SelectHTMLAttributes } from 'react'
import { ChevronDown } from 'lucide-react'
import { cn } from '@/lib/utils'
import { Field } from './Field'

export interface SelectProps extends SelectHTMLAttributes<HTMLSelectElement> {
  label?: string
  error?: string
  hint?: string
  options: { value: string; label: string }[]
}

export const Select = forwardRef<HTMLSelectElement, SelectProps>(function Select(
  {
    label,
    error,
    hint,
    id,
    className,
    options,
    required,
    'aria-describedby': ariaDescribedBy,
    ...props
  },
  ref,
) {
  const autoId = useId()
  const selectId = id ?? autoId
  const messageId = error ? `${selectId}-error` : hint ? `${selectId}-hint` : undefined
  const describedBy = [ariaDescribedBy, messageId].filter(Boolean).join(' ') || undefined
  const select = (
    <div className="relative">
      <select
        ref={ref}
        id={selectId}
        required={required}
        aria-invalid={error ? true : undefined}
        aria-describedby={describedBy}
        className={cn(
          'h-10 w-full appearance-none rounded-xl border border-stroke-subtle bg-solid pr-9 pl-3 text-sm text-ink tnum',
          'transition-[border-color] duration-200',
          'hover:border-ink/20 focus:border-accent disabled:cursor-not-allowed disabled:opacity-60',
          error && 'border-danger',
          className,
        )}
        {...props}
      >
        {options.map((option) => (
          <option key={option.value} value={option.value}>
            {option.label}
          </option>
        ))}
      </select>
      <ChevronDown
        aria-hidden
        className="pointer-events-none absolute top-1/2 right-3 size-4 -translate-y-1/2 text-ink-muted"
      />
    </div>
  )
  if (!label) return select
  return (
    <Field
      label={label}
      htmlFor={selectId}
      required={required}
      error={error}
      hint={hint}
      errorId={error ? messageId : undefined}
      hintId={!error && hint ? messageId : undefined}
    >
      {select}
    </Field>
  )
})
