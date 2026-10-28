import { NavLink, useLocation } from 'react-router-dom'
import {
  CircleUserRound,
  Database,
  HeartPulse,
  Info,
  Lock,
  LogOut,
  Moon,
  Radiation,
  SlidersHorizontal,
  Sun,
  Volume2,
  VolumeX,
  Wrench,
} from 'lucide-react'
import { isAdmin, isCycleActive, useAppDispatch, useAppState } from '@/app/store'
import { Tooltip } from '@/components/ui/Tooltip'
import { t } from '@/content/i18n'
import { cn } from '@/lib/utils'

const activityItemClass =
  'group relative flex size-12 shrink-0 items-center justify-center text-ink-muted transition-colors duration-150 hover:bg-ink/8 hover:text-ink'

const activityTooltipClass =
  'rounded-sm border border-white/10 bg-[#252526] px-2 py-1 text-[#f3f3f3]'

/** Barra de atividades fixa, inspirada na navegação lateral do VS Code. */
export function NavigationDock() {
  const state = useAppState()
  const dispatch = useAppDispatch()
  const location = useLocation()
  const isDark = state.theme === 'dark'
  const admin = isAdmin(state)
  const user = state.auth.user
  const navItems = [
    { to: '/leitura', label: t.nav.reading, icon: Radiation, adminOnly: false },
    { to: '/resultados', label: t.nav.results, icon: Database, adminOnly: false },
    { to: '/autoteste', label: t.nav.autotest, icon: HeartPulse, adminOnly: false },
    { to: '/configuracoes', label: t.nav.settings, icon: SlidersHorizontal, adminOnly: true },
    { to: '/manutencao', label: t.nav.maintenance, icon: Wrench, adminOnly: true },
  ]

  return (
    <nav
      aria-label={t.nav.main}
      className="relative z-20 flex w-12 shrink-0 flex-col self-stretch border-r border-stroke-subtle bg-solid-subtle"
    >
      <div className="flex flex-1 flex-col items-center">
        {navItems.map((item) => {
          const locked = item.adminOnly && !admin
          const Icon = item.icon
          const active = location.pathname.startsWith(item.to)

          const content = (
            <>
              <span className="relative flex shrink-0 items-center justify-center">
                <Icon className="size-[22px]" strokeWidth={1.7} aria-hidden />
                {locked ? (
                  <Lock
                    className="absolute -right-1.5 -bottom-1.5 size-3 rounded-full bg-solid-subtle p-px text-warning"
                    aria-hidden
                  />
                ) : null}
              </span>
              {locked ? <span className="sr-only">({t.nav.locked})</span> : null}
            </>
          )

          const classes = cn(
            activityItemClass,
            active &&
              'bg-ink/7 text-ink before:absolute before:inset-y-2 before:left-0 before:w-0.5 before:rounded-r-full before:bg-accent-strong',
          )

          // Itens bloqueados continuam navegáveis: a página explica a restrição.
          const inner = (
            <NavLink
              key={item.to}
              to={item.to}
              className={classes}
              aria-label={locked ? `${item.label} — ${t.nav.locked}` : item.label}
            >
              {content}
            </NavLink>
          )

          return (
            <Tooltip
              key={item.to}
              content={locked ? `${item.label} — ${t.nav.locked}` : item.label}
              side="right"
              className="w-full"
              bubbleClassName={activityTooltipClass}
              delayMs={500}
            >
              {inner}
            </Tooltip>
          )
        })}
      </div>

      <div className="flex flex-col items-center">
        <Tooltip
          content={isDark ? t.nav.themeLight : t.nav.themeDark}
          side="right"
          className="w-full"
          bubbleClassName={activityTooltipClass}
          delayMs={500}
        >
          <button
            onClick={() => dispatch({ type: 'SET_THEME', theme: isDark ? 'light' : 'dark' })}
            aria-label={isDark ? t.nav.themeLight : t.nav.themeDark}
            className={activityItemClass}
          >
            {isDark ? (
              <Sun className="size-[22px]" strokeWidth={1.7} aria-hidden />
            ) : (
              <Moon className="size-[22px]" strokeWidth={1.7} aria-hidden />
            )}
          </button>
        </Tooltip>

        <Tooltip
          content={state.soundEnabled ? t.nav.soundOn : t.nav.soundOff}
          side="right"
          className="w-full"
          bubbleClassName={activityTooltipClass}
          delayMs={500}
        >
          <button
            onClick={() => dispatch({ type: 'TOGGLE_SOUND' })}
            aria-label={t.nav.sound}
            aria-pressed={state.soundEnabled}
            className={activityItemClass}
          >
            {state.soundEnabled ? (
              <Volume2 className="size-[22px]" strokeWidth={1.7} aria-hidden />
            ) : (
              <VolumeX className="size-[22px]" strokeWidth={1.7} aria-hidden />
            )}
            <span
              aria-hidden
              className={cn(
                'absolute right-1.5 bottom-1.5 size-1.5 rounded-full',
                state.soundEnabled ? 'bg-success-strong' : 'bg-ink/25',
              )}
            />
          </button>
        </Tooltip>

        <Tooltip
          content={t.nav.about}
          side="right"
          className="w-full"
          bubbleClassName={activityTooltipClass}
          delayMs={500}
        >
          <button
            onClick={() => dispatch({ type: 'OPEN_ABOUT' })}
            aria-label={t.nav.about}
            className={activityItemClass}
          >
            <Info className="size-[22px]" strokeWidth={1.7} aria-hidden />
          </button>
        </Tooltip>

        <Tooltip
          content={user ? `${t.nav.account} — ${user.display_name}` : t.nav.account}
          side="right"
          className="w-full"
          bubbleClassName={activityTooltipClass}
          delayMs={500}
        >
          <NavLink
            to="/conta"
            aria-label={t.nav.account}
            className={cn(
              activityItemClass,
              location.pathname.startsWith('/conta') &&
                'bg-ink/7 text-ink before:absolute before:inset-y-2 before:left-0 before:w-0.5 before:rounded-r-full before:bg-accent-strong',
            )}
          >
            <CircleUserRound className="size-[22px]" strokeWidth={1.7} aria-hidden />
            {state.auth.rad && state.auth.rad.pending > 0 && state.auth.rad.linked ? (
              <span aria-hidden className="absolute right-1.5 bottom-1.5 size-1.5 rounded-full bg-warning" />
            ) : null}
          </NavLink>
        </Tooltip>

        <Tooltip
          content={isCycleActive(state) ? t.auth.errors.CYCLE_ACTIVE : t.nav.logout}
          side="right"
          className="w-full"
          bubbleClassName={activityTooltipClass}
          delayMs={500}
        >
          <button
            onClick={() => dispatch({ type: 'LOGOUT' })}
            aria-label={t.nav.logout}
            disabled={isCycleActive(state)}
            className={cn(activityItemClass, 'disabled:cursor-not-allowed disabled:opacity-40')}
          >
            <LogOut className="size-[22px]" strokeWidth={1.7} aria-hidden />
          </button>
        </Tooltip>
      </div>
    </nav>
  )
}
