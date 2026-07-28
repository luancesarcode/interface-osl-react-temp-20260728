import { cn } from '@/lib/utils'

export function Switch({
  checked,
  onChange,
  label,
  className,
  disabled = false,
}: {
  checked: boolean
  onChange: (checked: boolean) => void
  label: string
  className?: string
  disabled?: boolean
}) {
  return (
    <button
      type="button"
      role="switch"
      aria-checked={checked}
      aria-label={label}
      disabled={disabled}
      onClick={() => onChange(!checked)}
      className={cn(
        'relative inline-flex h-7 w-12 shrink-0 items-center rounded-full border transition-colors duration-200 disabled:cursor-not-allowed disabled:opacity-50',
        checked ? 'border-transparent bg-accent-strong' : 'border-stroke-subtle bg-ink/15',
        className,
      )}
    >
      <span
        aria-hidden
        className={cn(
          'inline-block size-5.5 rounded-full bg-white transition-transform duration-200',
          checked ? 'translate-x-[22px]' : 'translate-x-[3px]',
        )}
      />
    </button>
  )
}
