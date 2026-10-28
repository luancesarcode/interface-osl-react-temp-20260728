import { useNavigate } from 'react-router-dom'
import { Cable, HeartPulse, SlidersHorizontal } from 'lucide-react'
import { useAppDispatch } from '@/app/store'
import { Button } from '@/components/ui/Button'
import { GlassSurface } from '@/components/ui/Surface'
import { t } from '@/content/i18n'
import { useSerialConnection } from '@/lib/serialConnection'

/** Estado de boas-vindas/desconectado da página Leitura (ex-QuadroInicial). */
export function WelcomeState() {
  const dispatch = useAppDispatch()
  const navigate = useNavigate()
  const serial = useSerialConnection()

  return (
    <GlassSurface className="flex h-full flex-col items-center justify-center gap-5 px-8 py-10 text-center">
      <div className="flex w-full max-w-md items-center justify-center">
        <img
          src="./imagens/DosimetroPessoal_600x177.png"
          alt="Dosímetro pessoal OSL"
          className="max-h-36 w-auto object-contain"
          draggable={false}
        />
      </div>

      <div className="space-y-1.5">
        <h2 className="text-xl font-bold tracking-tight text-ink">{t.reading.welcome.title}</h2>
        <p className="mx-auto max-w-md text-sm text-ink-muted">{t.reading.welcome.message}</p>
      </div>

      <Button
        variant="primary"
        size="lg"
        onClick={() => dispatch({ type: 'CONNECT', ...serial.options })}
        data-autofocus
      >
        <Cable aria-hidden className="size-4.5" />
        {t.reading.welcome.prepare}
      </Button>

      <div className="flex flex-wrap items-center justify-center gap-2">
        <Button variant="ghost" size="sm" onClick={() => navigate('/autoteste')}>
          <HeartPulse aria-hidden className="size-4" />
          {t.reading.welcome.autotest}
        </Button>
        <Button variant="ghost" size="sm" onClick={() => navigate('/configuracoes')}>
          <SlidersHorizontal aria-hidden className="size-4" />
          {t.reading.welcome.settings}
        </Button>
      </div>

      <img
        src="./imagens/radinstruments_250x37.png"
        alt={t.app.vendor}
        className="mt-2 h-6 opacity-60"
        draggable={false}
      />
    </GlassSurface>
  )
}
