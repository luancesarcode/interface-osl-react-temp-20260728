import type { ReactNode } from 'react'
import { Lock } from 'lucide-react'
import { useAppDispatch, useAppState } from '@/app/store'
import { Button } from '@/components/ui/Button'
import { EmptyState } from '@/components/ui/EmptyState'
import { GlassSurface } from '@/components/ui/Surface'
import { t } from '@/content/i18n'
import type { ProtectedArea } from '@/types/ui'

/** Guarda visual de área protegida: exige sessão administrativa simulada. */
export function LockedGate({ area, children }: { area: ProtectedArea; children: ReactNode }) {
  const state = useAppState()
  const dispatch = useAppDispatch()

  if (state.adminUnlocked) return <>{children}</>

  return (
    <GlassSurface className="flex min-h-[420px] items-center justify-center">
      <EmptyState
        icon={<Lock />}
        title={t.login.lockedTitle}
        description={
          area === 'settings' ? t.login.contextSettings : t.login.contextMaintenance
        }
        action={
          <Button variant="primary" onClick={() => dispatch({ type: 'OPEN_LOGIN', area })} data-autofocus>
            <Lock aria-hidden className="size-4" />
            {t.login.unlock}
          </Button>
        }
      />
    </GlassSurface>
  )
}
