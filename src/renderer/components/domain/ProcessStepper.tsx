import { Check, X } from 'lucide-react'
import { cn } from '@/lib/utils'

export type StepperStatus = 'idle' | 'running' | 'done' | 'error'

/**
 * Stepper do processo: no máximo seis etapas estáveis, agrupando os
 * muitos estados do legado sem perder a mensagem específica da etapa.
 */
export function ProcessStepper({
  steps,
  activeStep,
  status,
  label,
}: {
  steps: string[]
  activeStep: number
  status: StepperStatus
  label: string
}) {
  return (
    <ol aria-label={label} className="flex items-start">
      {steps.map((step, index) => {
        const isDone = status === 'done' || index < activeStep
        const isCurrent = status !== 'done' && index === activeStep
        const isError = isCurrent && status === 'error'
        return (
          <li key={step} className="relative flex flex-1 flex-col items-center gap-1.5">
            {index > 0 ? (
              <span
                aria-hidden
                className={cn(
                  'absolute top-3.5 right-[calc(50%+14px)] left-[calc(-50%+14px)] h-0.5 -translate-y-1/2 rounded-full',
                  index <= activeStep || status === 'done' ? 'bg-accent' : 'bg-ink/12',
                )}
              />
            ) : null}
            <span
              aria-current={isCurrent ? 'step' : undefined}
              className={cn(
                'relative z-10 flex size-7 items-center justify-center rounded-full border text-xs font-semibold transition-colors duration-200',
                isDone && 'border-transparent bg-accent text-white',
                isCurrent && !isError && 'border-accent bg-accent-soft text-accent-strong',
                isError && 'border-danger bg-danger-soft text-danger',
                !isDone && !isCurrent && 'border-stroke-subtle bg-solid text-ink-muted',
              )}
            >
              {isDone ? (
                <Check className="size-4" aria-hidden />
              ) : isError ? (
                <X className="size-4" aria-hidden />
              ) : (
                index + 1
              )}
            </span>
            <span
              className={cn(
                'max-w-24 text-center text-[11px] leading-tight font-medium',
                isCurrent ? (isError ? 'text-danger' : 'text-accent-strong') : 'text-ink-muted',
              )}
            >
              {step}
            </span>
          </li>
        )
      })}
    </ol>
  )
}
