import { useEffect, useRef, useState, type FormEvent, type ReactNode } from 'react'
import { KeyRound, LogIn, LogOut, ShieldCheck } from 'lucide-react'
import { useAppDispatch, useAppState } from '@/app/store'
import { TitleBar } from '@/components/layout/TitleBar'
import { Button } from '@/components/ui/Button'
import { PasswordField, TextField } from '@/components/ui/Field'
import { GlassStrongSurface } from '@/components/ui/Surface'
import { useToast } from '@/components/ui/Toast'
import { t } from '@/content/i18n'
import { getBackendClient, localizedBackendError, localizedWarning } from '@/lib/backendClient'
import type { LoginResult } from '../../../shared/backend-contract'

/**
 * Exige uma sessão válida antes de mostrar a aplicação. A sessão vive no
 * backend: o renderer só reflete o estado e nunca vê hashes ou tokens.
 */
export function AuthGate({ children }: { children: ReactNode }) {
  const { auth, backendError } = useAppState()
  const toast = useToast()
  const signedIn = Boolean(auth.user)

  // Avisos da sessão anterior não aparecem para o próximo usuário.
  useEffect(() => {
    if (!signedIn) toast.clear()
  }, [signedIn, toast])

  if (auth.user && !auth.user.must_change_password) return <>{children}</>

  let content: ReactNode
  if (!auth.checked) {
    content = (
      <p role="status" className="text-sm text-ink-muted">
        {backendError ?? t.auth.checking}
      </p>
    )
  } else if (auth.user) {
    content = <ChangePasswordCard />
  } else {
    content = <LoginCard />
  }

  return (
    <div className="app-canvas flex h-full flex-col">
      <TitleBar />
      <main className="flex min-h-0 flex-1 items-center justify-center overflow-y-auto p-6">
        {content}
      </main>
    </div>
  )
}

function AuthCard({
  icon,
  title,
  subtitle,
  children,
}: {
  icon: ReactNode
  title: string
  subtitle: string
  children: ReactNode
}) {
  return (
    <GlassStrongSurface className="flex w-full max-w-[420px] flex-col gap-6 rounded-3xl p-8">
      <div className="flex flex-col items-center gap-4 text-center">
        <img src="./imagens/OSLmeter_300x116.png" alt="OSLMeter" className="h-14 w-auto" />
        <div className="flex items-center gap-2 text-accent-strong [&_svg]:size-5">{icon}</div>
        <div>
          <h1 className="text-xl font-bold tracking-tight text-ink">{title}</h1>
          <p className="mt-1 text-sm text-ink-muted">{subtitle}</p>
        </div>
      </div>
      {children}
      <p className="text-center text-[11px] text-ink-muted">{t.auth.footer}</p>
    </GlassStrongSurface>
  )
}

/** Erros ficam guardados como recebidos e são traduzidos ao renderizar (troca de idioma). */
function FormError({ error }: { error: unknown }) {
  return (
    <div aria-live="polite">
      {error ? (
        <p role="alert" className="rounded-xl bg-danger-soft px-3 py-2 text-sm font-medium text-danger">
          {localizedBackendError(error)}
        </p>
      ) : null}
    </div>
  )
}

const ENDED_REASONS: Record<string, () => string> = {
  session_expired: () => t.auth.sessionExpired,
  account_disabled: () => t.auth.accountDisabled,
  backend_restarted: () => t.auth.backendRestarted,
}

function useLoginCompletion() {
  const dispatch = useAppDispatch()
  const toast = useToast()
  return (result: LoginResult) => {
    if (!result.authenticated || !result.user || !result.source) return
    dispatch({ type: 'AUTH_SIGNED_IN', user: result.user, source: result.source })
    // Com troca de senha obrigatória, a boas-vindas espera a senha definitiva.
    if (!result.user.must_change_password) {
      toast.push({ title: `${t.auth.welcome} ${result.user.display_name}`, tone: 'success' })
    }
    for (const warning of result.warnings ?? []) {
      toast.push({ title: localizedWarning(warning), tone: 'warning' })
    }
  }
}

function LoginCard() {
  const { auth } = useAppState()
  const backend = getBackendClient()
  const complete = useLoginCompletion()
  const codeRef = useRef<HTMLInputElement>(null)
  const [step, setStep] = useState<'credentials' | 'mfa'>(auth.mfaPending ? 'mfa' : 'credentials')
  const [identifier, setIdentifier] = useState('')
  const [password, setPassword] = useState('')
  const [code, setCode] = useState('')
  // Guarda só quais campos faltam; o texto é traduzido ao renderizar.
  const [missing, setMissing] = useState<{ identifier?: boolean; password?: boolean; code?: boolean }>({})
  const [error, setError] = useState<unknown>(null)
  const [busy, setBusy] = useState(false)
  const endedReason = !error && auth.endedReason ? ENDED_REASONS[auth.endedReason]?.() : undefined

  useEffect(() => {
    if (step === 'mfa') codeRef.current?.focus()
  }, [step])

  async function run(action: () => Promise<LoginResult>) {
    if (!backend) return
    setBusy(true)
    setError(null)
    try {
      const result = await action()
      if (result.mfa_required) {
        setStep('mfa')
        setCode('')
      } else {
        complete(result)
      }
    } catch (failure) {
      setError(failure)
    } finally {
      setBusy(false)
    }
  }

  function submitCredentials(event: FormEvent) {
    event.preventDefault()
    const next = { identifier: !identifier.trim(), password: !password }
    setMissing(next)
    if (next.identifier || next.password) {
      setError(null)
      return
    }
    void run(() => backend!.authenticate(identifier.trim(), password))
  }

  function submitCode(event: FormEvent) {
    event.preventDefault()
    if (!code.trim()) {
      setMissing({ code: true })
      setError(null)
      return
    }
    setMissing({})
    void run(() => backend!.verifyMfa(code.trim()))
  }

  if (step === 'mfa') {
    return (
      <AuthCard icon={<ShieldCheck aria-hidden />} title={t.auth.mfaTitle} subtitle={t.auth.mfaSubtitle}>
        <form className="flex flex-col gap-4" onSubmit={submitCode} noValidate>
          <TextField
            ref={codeRef}
            label={t.auth.mfaCode}
            required
            value={code}
            onChange={(event) => setCode(event.target.value)}
            error={missing.code ? t.auth.mfaRequired : undefined}
            inputMode="numeric"
            autoComplete="one-time-code"
          />
          <FormError error={error} />
          <div className="flex gap-2">
            <Button
              type="button"
              variant="ghost"
              onClick={() => {
                setStep('credentials')
                setPassword('')
                setError(null)
              }}
            >
              {t.auth.back}
            </Button>
            <Button type="submit" variant="primary" className="flex-1" loading={busy}>
              {t.auth.verify}
            </Button>
          </div>
        </form>
      </AuthCard>
    )
  }

  return (
    <AuthCard icon={<LogIn aria-hidden />} title={t.auth.title} subtitle={t.auth.subtitle}>
      <form className="flex flex-col gap-4" onSubmit={submitCredentials} noValidate>
        <TextField
          label={t.auth.identifier}
          required
          value={identifier}
          onChange={(event) => setIdentifier(event.target.value)}
          error={missing.identifier ? t.auth.identifierRequired : undefined}
          hint={t.auth.identifierHint}
          autoComplete="username"
          autoFocus
        />
        <PasswordField
          label={t.auth.password}
          required
          value={password}
          onChange={(event) => setPassword(event.target.value)}
          error={missing.password ? t.auth.passwordRequired : undefined}
          autoComplete="current-password"
        />
        {endedReason ? (
          <p role="status" className="rounded-xl bg-warning-soft px-3 py-2 text-sm font-medium text-warning">
            {endedReason}
          </p>
        ) : null}
        <FormError error={error} />
        <Button type="submit" variant="primary" size="lg" loading={busy}>
          {t.auth.enter}
        </Button>
      </form>
    </AuthCard>
  )
}

function ChangePasswordCard() {
  const dispatch = useAppDispatch()
  const backend = getBackendClient()
  const [current, setCurrent] = useState('')
  const [next, setNext] = useState('')
  const [confirm, setConfirm] = useState('')
  const [error, setError] = useState<unknown>(null)
  const [mismatch, setMismatch] = useState(false)
  const [busy, setBusy] = useState(false)

  useEffect(() => setMismatch(false), [next, confirm])

  async function submit(event: FormEvent) {
    event.preventDefault()
    if (!backend) return
    if (next !== confirm) {
      setMismatch(true)
      return
    }
    setBusy(true)
    setError(null)
    try {
      // O backend emite auth.changed com o usuário atualizado e a aplicação é liberada.
      await backend.changePassword(current, next)
    } catch (failure) {
      setError(failure)
    } finally {
      setBusy(false)
    }
  }

  return (
    <AuthCard icon={<KeyRound aria-hidden />} title={t.auth.changeTitle} subtitle={t.auth.changeSubtitle}>
      <form className="flex flex-col gap-4" onSubmit={submit} noValidate>
        <PasswordField
          label={t.auth.currentPassword}
          required
          value={current}
          onChange={(event) => setCurrent(event.target.value)}
          autoComplete="current-password"
          autoFocus
        />
        <PasswordField
          label={t.auth.newPassword}
          required
          value={next}
          onChange={(event) => setNext(event.target.value)}
          hint={t.auth.passwordRule}
          autoComplete="new-password"
        />
        <PasswordField
          label={t.auth.confirmPassword}
          required
          value={confirm}
          onChange={(event) => setConfirm(event.target.value)}
          error={mismatch ? t.auth.mismatch : undefined}
          autoComplete="new-password"
        />
        <FormError error={error} />
        <div className="flex gap-2">
          <Button type="button" variant="ghost" onClick={() => dispatch({ type: 'LOGOUT' })}>
            <LogOut aria-hidden className="size-4" />
            {t.nav.logout}
          </Button>
          <Button type="submit" variant="primary" className="flex-1" loading={busy}>
            {t.auth.save}
          </Button>
        </div>
      </form>
    </AuthCard>
  )
}
