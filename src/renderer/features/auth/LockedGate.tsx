import type { ReactNode } from 'react'
import { Lock } from 'lucide-react'
import { isAdmin, isCycleActive, useAppDispatch, useAppState } from '@/app/store'
import { Button } from '@/components/ui/Button'
import { EmptyState } from '@/components/ui/EmptyState'
import { GlassSurface } from '@/components/ui/Surface'
import { t } from '@/content/i18n'

/** Áreas administrativas: o backend também recusa as operações a quem não é administrador. */
export function LockedGate({ children }: { children: ReactNode }) {
  const state = useAppState()
  const dispatch = useAppDispatch()

  if (isAdmin(state)) return <>{children}</>

  return (
    <GlassSurface className="flex min-h-[420px] items-center justify-center">
      <EmptyState
        icon={<Lock />}
        title={t.auth.restricted}
        description={t.auth.restrictedDescription}
        action={
          <Button
            variant="primary"
            onClick={() => dispatch({ type: 'LOGOUT' })}
            disabled={isCycleActive(state)}
            title={isCycleActive(state) ? t.auth.errors.CYCLE_ACTIVE : undefined}
            autoFocus
          >
            {t.auth.switchUser}
          </Button>
        }
      />
    </GlassSurface>
  )
}
