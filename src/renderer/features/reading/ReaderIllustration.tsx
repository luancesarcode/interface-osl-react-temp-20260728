import { cn } from '@/lib/utils'

/**
 * Ilustração do dosímetro/leitor com brilho animado durante o ciclo.
 * Respeita prefers-reduced-motion via CSS global.
 */
export function ReaderIllustration({ running }: { running: boolean }) {
  return (
    <div
      aria-hidden
      className="relative flex h-32 w-24 shrink-0 items-center justify-center overflow-hidden rounded-2xl border border-stroke-subtle bg-[linear-gradient(180deg,var(--solid-subtle),var(--solid))]"
    >
      <img
        src="./imagens/DosimetroRAD_273x687.png"
        alt=""
        className="relative h-24 w-auto object-contain"
        draggable={false}
      />
      <span
        className={cn(
          'absolute right-2.5 bottom-2.5 size-2.5 rounded-full transition-colors duration-300',
          running ? 'bg-accent animate-pulse-soft' : 'bg-success-strong',
        )}
      />
    </div>
  )
}
