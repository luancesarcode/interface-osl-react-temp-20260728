import { forwardRef, type ButtonHTMLAttributes } from 'react'
import { Loader2 } from 'lucide-react'
import { cn } from '@/lib/utils'

type ButtonVariant = 'primary' | 'secondary' | 'ghost' | 'danger' | 'danger-ghost'
type ButtonSize = 'sm' | 'md' | 'lg'

export interface ButtonProps extends ButtonHTMLAttributes<HTMLButtonElement> {
  variant?: ButtonVariant
  size?: ButtonSize
  loading?: boolean
}

const variantClasses: Record<ButtonVariant, string> = {
  // Desabilitado em cinza neutro: tons pastel pareciam ativos e tinham pouco contraste.
  primary:
    'bg-accent-strong text-white hover:brightness-110 active:brightness-95 disabled:bg-ink/10 disabled:text-ink-muted disabled:hover:brightness-100',
  secondary:
    'bg-solid text-ink hairline hover:bg-solid-subtle active:bg-solid-subtle/70 disabled:opacity-50',
  ghost:
    'text-ink hover:bg-ink/8 active:bg-ink/12 disabled:opacity-50',
  danger:
    'bg-danger-strong text-white hover:brightness-110 active:brightness-95 disabled:bg-ink/10 disabled:text-ink-muted disabled:hover:brightness-100',
  'danger-ghost':
    'text-danger hover:bg-danger-soft active:bg-danger-soft/70 disabled:opacity-50',
}

const sizeClasses: Record<ButtonSize, string> = {
  sm: 'h-9 px-3 text-[13px] gap-1.5 rounded-[10px]',
  md: 'h-10 px-4 text-sm gap-2 rounded-xl',
  lg: 'h-11 px-5 text-[15px] gap-2 rounded-xl',
}

export const Button = forwardRef<HTMLButtonElement, ButtonProps>(function Button(
  { variant = 'secondary', size = 'md', loading = false, disabled, className, children, ...props },
  ref,
) {
  return (
    <button
      ref={ref}
      disabled={disabled || loading}
      className={cn(
        'inline-flex select-none items-center justify-center font-medium whitespace-nowrap',
        'transition-[background-color,filter,transform] duration-200',
        'disabled:cursor-not-allowed',
        variantClasses[variant],
        sizeClasses[size],
        className,
      )}
      {...props}
    >
      {loading ? <Loader2 className="size-4 animate-spin-slow" aria-hidden /> : null}
      {children}
    </button>
  )
})

export interface IconButtonProps extends ButtonHTMLAttributes<HTMLButtonElement> {
  label: string
  variant?: ButtonVariant
  size?: 'sm' | 'md' | 'lg'
}

const iconSizeClasses = {
  sm: 'size-9 rounded-[10px] [&_svg]:size-4',
  md: 'size-10 rounded-xl [&_svg]:size-5',
  lg: 'size-11 rounded-xl [&_svg]:size-5',
}

export const IconButton = forwardRef<HTMLButtonElement, IconButtonProps>(function IconButton(
  { label, variant = 'ghost', size = 'md', className, children, ...props },
  ref,
) {
  return (
    <button
      ref={ref}
      aria-label={label}
      title={label}
      className={cn(
        'inline-flex shrink-0 select-none items-center justify-center',
        'transition-[background-color,filter] duration-200 disabled:cursor-not-allowed',
        variantClasses[variant],
        iconSizeClasses[size],
        className,
      )}
      {...props}
    >
      {children}
    </button>
  )
})
