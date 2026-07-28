import { BookOpenText, ExternalLink, Globe } from 'lucide-react'
import { useAppDispatch, useAppState } from '@/app/store'
import { Dialog } from '@/components/ui/Dialog'
import { useToast } from '@/components/ui/Toast'
import { t } from '@/content/i18n'

/** Sobre: produto, fabricante, versão, manual e site (links demonstrativos). */
export function AboutDialog() {
  const state = useAppState()
  const dispatch = useAppDispatch()
  const toast = useToast()

  function demoLink(label: string) {
    toast.push({ title: label, description: t.about.demoLink, tone: 'info' })
  }

  return (
    <Dialog
      open={state.aboutOpen}
      onClose={() => dispatch({ type: 'CLOSE_ABOUT' })}
      title={t.about.title}
      widthClass="max-w-lg"
    >
      <div className="flex flex-col items-center gap-4 text-center">
        <div className="flex flex-col items-center gap-2">
          <img
            src="./imagens/OSLmeter_300x116.png"
            alt={t.about.product}
            className="h-14 w-auto object-contain"
            draggable={false}
          />
          <img
            src="./imagens/radinstruments_250x37.png"
            alt={t.app.vendor}
            className="h-5 w-auto object-contain opacity-80"
            draggable={false}
          />
        </div>

        <div>
          <p className="text-lg font-bold tracking-tight text-ink">
            {t.about.product} <span className="font-normal text-ink-muted">— {t.about.tagline}</span>
          </p>
          <p className="mt-1 text-sm font-medium text-accent-strong">{t.about.version}</p>
          <p className="mx-auto mt-2 max-w-sm text-sm text-ink-muted">{t.about.description}</p>
        </div>

        <div className="grid w-full grid-cols-2 gap-3">
          <button
            onClick={() => demoLink(t.about.manual)}
            className="flex items-center gap-3 rounded-2xl border border-stroke-subtle bg-solid px-4 py-3 text-left transition-colors duration-200 hover:border-accent/50 hover:bg-accent-soft/40"
          >
            <BookOpenText className="size-5 shrink-0 text-accent-strong" aria-hidden />
            <span>
              <span className="block text-sm font-semibold text-ink">{t.about.manual}</span>
              <span className="block text-xs text-ink-muted">{t.about.manualHint}</span>
            </span>
          </button>
          <button
            onClick={() => demoLink(t.about.site)}
            className="flex items-center gap-3 rounded-2xl border border-stroke-subtle bg-solid px-4 py-3 text-left transition-colors duration-200 hover:border-accent/50 hover:bg-accent-soft/40"
          >
            <Globe className="size-5 shrink-0 text-accent-strong" aria-hidden />
            <span>
              <span className="flex items-center gap-1 text-sm font-semibold text-ink">
                {t.about.site}
                <ExternalLink className="size-3.5" aria-hidden />
              </span>
              <span className="block text-xs text-ink-muted">{t.about.siteHint}</span>
            </span>
          </button>
        </div>

        <div className="text-xs text-ink-muted">
          <p>{t.about.legal}</p>
          <p>{t.about.legalExtra}</p>
        </div>
      </div>
    </Dialog>
  )
}
