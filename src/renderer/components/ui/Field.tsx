import {
  forwardRef,
  useId,
  useState,
  type InputHTMLAttributes,
  type ReactNode,
} from 'react'
import { Eye, EyeOff } from 'lucide-react'
import { t } from '@/content/i18n'
import { cn } from '@/lib/utils'

/* ------------------------------ Field (wrapper) ------------------------------ */

export function Field({
  label,
  htmlFor,
  required,
  error,
  hint,
  children,
  className,
  errorId,
  hintId,
}: {
  label: string
  htmlFor?: string
  required?: boolean
  error?: string
  hint?: string
  children: ReactNode
  className?: string
  errorId?: string
  hintId?: string
}) {
  return (
    <div className={cn('flex flex-col gap-1.5', className)}>
      <label htmlFor={htmlFor} className="text-[13px] font-medium text-ink">
        {label}
        {required ? (
          <span className="ml-0.5 text-danger" aria-hidden>
            *
          </span>
        ) : null}
      </label>
      {children}
      {error ? (
        <p id={errorId} role="alert" className="text-xs font-medium text-danger">
          {error}
        </p>
      ) : hint ? (
        <p id={hintId} className="text-xs text-ink-muted">{hint}</p>
      ) : null}
    </div>
  )
}

const inputBase =
  'h-10 w-full rounded-xl border border-stroke-subtle bg-solid px-3 text-sm text-ink tnum placeholder:text-ink-muted/70 transition-colors duration-200 hover:border-ink/20 focus:border-accent disabled:cursor-not-allowed disabled:opacity-60'

/* --------------------------------- TextField --------------------------------- */

export interface TextFieldProps extends InputHTMLAttributes<HTMLInputElement> {
  label?: string
  error?: string
  hint?: string
}

export const TextField = forwardRef<HTMLInputElement, TextFieldProps>(function TextField(
  {
    label,
    error,
    hint,
    id,
    className,
    required,
    'aria-describedby': ariaDescribedBy,
    ...props
  },
  ref,
) {
  const autoId = useId()
  const inputId = id ?? autoId
  const messageId = error ? `${inputId}-error` : hint ? `${inputId}-hint` : undefined
  const describedBy = [ariaDescribedBy, messageId].filter(Boolean).join(' ') || undefined
  const input = (
    <input
      ref={ref}
      id={inputId}
      required={required}
      aria-invalid={error ? true : undefined}
      aria-describedby={describedBy}
      className={cn(inputBase, error && 'border-danger', className)}
      {...props}
    />
  )
  if (!label) return input
  return (
    <Field
      label={label}
      htmlFor={inputId}
      required={required}
      error={error}
      hint={hint}
      errorId={error ? messageId : undefined}
      hintId={!error && hint ? messageId : undefined}
    >
      {input}
    </Field>
  )
})

/* -------------------------------- PasswordField ------------------------------- */

export const PasswordField = forwardRef<HTMLInputElement, TextFieldProps>(function PasswordField(
  {
    label,
    error,
    hint,
    id,
    className,
    required,
    'aria-describedby': ariaDescribedBy,
    ...props
  },
  ref,
) {
  const autoId = useId()
  const inputId = id ?? autoId
  const messageId = error ? `${inputId}-error` : hint ? `${inputId}-hint` : undefined
  const describedBy = [ariaDescribedBy, messageId].filter(Boolean).join(' ') || undefined
  const [visible, setVisible] = useState(false)
  const input = (
    <div className="relative">
      <input
        ref={ref}
        id={inputId}
        type={visible ? 'text' : 'password'}
        required={required}
        aria-invalid={error ? true : undefined}
        aria-describedby={describedBy}
        className={cn(inputBase, 'pr-11', error && 'border-danger', className)}
        {...props}
      />
      <button
        type="button"
        aria-label={visible ? t.auth.hidePassword : t.auth.showPassword}
        aria-pressed={visible}
        onClick={() => setVisible((v) => !v)}
        className="absolute inset-y-0 right-0 flex w-10 items-center justify-center rounded-r-xl text-ink-muted transition-colors duration-200 hover:text-ink"
      >
        {visible ? <EyeOff className="size-4" aria-hidden /> : <Eye className="size-4" aria-hidden />}
      </button>
    </div>
  )
  if (!label) return input
  return (
    <Field
      label={label}
      htmlFor={inputId}
      required={required}
      error={error}
      hint={hint}
      errorId={error ? messageId : undefined}
      hintId={!error && hint ? messageId : undefined}
    >
      {input}
    </Field>
  )
})
