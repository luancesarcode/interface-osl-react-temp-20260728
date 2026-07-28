import { useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { Lock } from 'lucide-react'
import { useAppDispatch, useAppState } from '@/app/store'
import { Button } from '@/components/ui/Button'
import { Dialog } from '@/components/ui/Dialog'
import { PasswordField, TextField } from '@/components/ui/Field'
import { useToast } from '@/components/ui/Toast'
import { t } from '@/content/i18n'
import { getBackendClient } from '@/lib/backendClient'

/**
 * Login local validado pelo backend. O renderer nunca recebe o hash.
 */
export function LoginDialog() {
  const state = useAppState()
  const dispatch = useAppDispatch()
  const navigate = useNavigate()
  const toast = useToast()
  const backend = getBackendClient()

  const [user, setUser] = useState('')
  const [password, setPassword] = useState('')
  const [errors, setErrors] = useState<{ user?: string; password?: string; form?: string }>({})

  const open = state.loginOpen

  useEffect(() => {
    if (open) {
      setUser('')
      setPassword('')
      setErrors({})
    }
  }, [open])

  const context =
    state.loginArea === 'settings'
      ? t.login.contextSettings
      : state.loginArea === 'maintenance'
        ? t.login.contextMaintenance
        : t.login.contextGeneric

  function close() {
    dispatch({ type: 'CLOSE_LOGIN' })
  }

  function submit() {
    const next: typeof errors = {}
    if (!user.trim()) next.user = t.login.userRequired
    if (!password) next.password = t.login.passwordRequired
    if (Object.keys(next).length > 0) {
      setErrors(next)
      return
    }
    if (backend) {
      void backend
        .authenticate(user, password)
        .then(() => completeLogin())
        .catch(() => setErrors({ form: t.login.invalid }))
      return
    }
    if (user.trim().toLowerCase() !== 'admin' || password !== 'demo3001') {
      setErrors({ form: t.login.invalid })
      return
    }
    completeLogin()
  }

  function completeLogin() {
    dispatch({ type: 'LOGIN_SUCCESS' })
    toast.push({ title: t.login.success, tone: 'success' })
    if (state.loginArea === 'settings') navigate('/configuracoes')
    if (state.loginArea === 'maintenance') navigate('/manutencao')
  }

  return (
    <Dialog
      open={open}
      onClose={close}
      title={t.login.title}
      subtitle={context}
      icon={<Lock aria-hidden />}
      footer={
        <>
          <Button variant="ghost" onClick={close}>
            {t.login.cancel}
          </Button>
          <Button variant="primary" onClick={submit}>
            {t.login.enter}
          </Button>
        </>
      }
    >
      <form
        className="flex flex-col gap-4"
        onSubmit={(event) => {
          event.preventDefault()
          submit()
        }}
      >
        <TextField
          label={t.login.user}
          required
          value={user}
          onChange={(event) => setUser(event.target.value)}
          error={errors.user}
          autoComplete="username"
          data-autofocus
        />
        <PasswordField
          label={t.login.password}
          required
          value={password}
          onChange={(event) => setPassword(event.target.value)}
          error={errors.password}
          autoComplete="current-password"
        />
        <div aria-live="polite">
          {errors.form ? (
            <p role="alert" className="rounded-xl bg-danger-soft px-3 py-2 text-sm font-medium text-danger">
              {errors.form}
            </p>
          ) : null}
        </div>
        <p className="text-xs text-ink-muted">{t.login.demoHint}</p>
        <button type="submit" className="sr-only" tabIndex={-1} aria-hidden>
          {t.login.enter}
        </button>
      </form>
    </Dialog>
  )
}
