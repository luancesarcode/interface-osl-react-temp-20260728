import { useCallback, useEffect, useState, type FormEvent } from 'react'
import { CloudUpload, KeyRound, RefreshCw, ShieldCheck, Unlink, UserPlus, UserRound, Users } from 'lucide-react'
import { isAdmin, useAppDispatch, useAppState } from '@/app/store'
import { PageHeader } from '@/components/layout/PageHeader'
import { Badge } from '@/components/ui/Badge'
import { Button } from '@/components/ui/Button'
import { DataTable, type ColumnDef } from '@/components/ui/DataTable'
import { Dialog } from '@/components/ui/Dialog'
import { PasswordField, TextField } from '@/components/ui/Field'
import { Select } from '@/components/ui/Select'
import { GlassSurface } from '@/components/ui/Surface'
import { Switch } from '@/components/ui/Switch'
import { Tabs } from '@/components/ui/Tabs'
import { useToast } from '@/components/ui/Toast'
import { t } from '@/content/i18n'
import { getBackendClient, localizedBackendError } from '@/lib/backendClient'
import { formatDateTime } from '@/lib/format'
import type { AuthUser, RadSyncStatus, UserRole } from '../../../shared/backend-contract'

type AccountTab = 'profile' | 'rad' | 'users'

export function AccountPage() {
  const state = useAppState()
  const admin = isAdmin(state)
  const [tab, setTab] = useState<AccountTab>('profile')

  const items = [
    { value: 'profile' as const, label: t.account.tabProfile, icon: <UserRound className="size-4" aria-hidden /> },
    { value: 'rad' as const, label: t.account.tabRad, icon: <CloudUpload className="size-4" aria-hidden /> },
    ...(admin
      ? [{ value: 'users' as const, label: t.account.tabUsers, icon: <Users className="size-4" aria-hidden /> }]
      : []),
  ]

  return (
    <div className="mx-auto flex max-w-[1500px] flex-col gap-5 p-5 xl:p-6">
      <PageHeader title={t.account.title} subtitle={t.account.subtitle} />
      <Tabs label={t.account.title} value={tab} onChange={setTab} items={items} />
      {tab === 'profile' ? <ProfilePanel /> : null}
      {tab === 'rad' ? <RadPanel /> : null}
      {tab === 'users' && admin ? <UsersPanel /> : null}
    </div>
  )
}

function useErrorToast() {
  const toast = useToast()
  return useCallback(
    (error: unknown) => toast.push({ title: localizedBackendError(error), tone: 'danger' }),
    [toast],
  )
}

function roleLabel(role: UserRole): string {
  return role === 'admin' ? t.account.admin : t.account.operator
}

function InfoRow({ label, value }: { label: string; value: React.ReactNode }) {
  return (
    <div className="flex flex-col gap-0.5">
      <dt className="text-[11px] font-semibold text-ink-muted">{label}</dt>
      <dd className="text-sm text-ink">{value}</dd>
    </div>
  )
}

/* -------------------------------- Minha conta -------------------------------- */

function ProfilePanel() {
  const { auth } = useAppState()
  const backend = getBackendClient()
  const toast = useToast()
  const showError = useErrorToast()
  const user = auth.user
  const [current, setCurrent] = useState('')
  const [next, setNext] = useState('')
  const [confirm, setConfirm] = useState('')
  const [busy, setBusy] = useState(false)
  if (!user) return null

  async function submit(event: FormEvent) {
    event.preventDefault()
    if (!backend) return
    if (next !== confirm) {
      toast.push({ title: t.auth.mismatch, tone: 'danger' })
      return
    }
    setBusy(true)
    try {
      await backend.changePassword(current, next)
      setCurrent('')
      setNext('')
      setConfirm('')
      toast.push({ title: t.account.passwordChanged, tone: 'success' })
    } catch (error) {
      showError(error)
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="grid gap-4 lg:grid-cols-2">
      <GlassSurface className="rounded-2xl p-5">
        <dl className="grid grid-cols-2 gap-4">
          <InfoRow label={t.account.name} value={user.display_name} />
          <InfoRow label={t.account.username} value={user.username} />
          <InfoRow label={t.account.role} value={<Badge tone="accent">{roleLabel(user.role)}</Badge>} />
          <InfoRow
            label={t.account.source}
            value={
              <span className="flex flex-wrap gap-1.5">
                <Badge tone="neutral">{user.source === 'rad' ? t.account.sourceRad : t.account.sourceLocal}</Badge>
                {auth.source === 'rad-offline' ? <Badge tone="warning">{t.account.sessionOffline}</Badge> : null}
              </span>
            }
          />
          <InfoRow
            label={t.account.lastLogin}
            value={user.last_login_at ? formatDateTime(user.last_login_at) : '—'}
          />
        </dl>
      </GlassSurface>
      <GlassSurface className="rounded-2xl p-5">
        {user.source === 'local' ? (
          <form className="flex flex-col gap-3" onSubmit={submit}>
            <h2 className="flex items-center gap-2 text-sm font-semibold text-ink">
              <KeyRound className="size-4" aria-hidden />
              {t.account.changePassword}
            </h2>
            <PasswordField
              label={t.auth.currentPassword}
              required
              value={current}
              onChange={(e) => setCurrent(e.target.value)}
              autoComplete="current-password"
            />
            <PasswordField
              label={t.auth.newPassword}
              required
              value={next}
              onChange={(e) => setNext(e.target.value)}
              hint={t.auth.passwordRule}
              autoComplete="new-password"
            />
            <PasswordField
              label={t.auth.confirmPassword}
              required
              value={confirm}
              onChange={(e) => setConfirm(e.target.value)}
              autoComplete="new-password"
            />
            <Button type="submit" variant="primary" loading={busy} className="self-start">
              {t.auth.save}
            </Button>
          </form>
        ) : (
          <p className="text-sm text-ink-muted">{t.account.radPasswordHint}</p>
        )}
      </GlassSurface>
    </div>
  )
}

/* ------------------------------ Integração RAD ------------------------------- */

function RadPanel() {
  const state = useAppState()
  const dispatch = useAppDispatch()
  const admin = isAdmin(state)
  const rad = state.auth.rad
  const backend = getBackendClient()
  const toast = useToast()
  const showError = useErrorToast()
  const [baseUrl, setBaseUrl] = useState(rad?.base_url ?? '')
  const [busy, setBusy] = useState(false)
  const [confirmUnlink, setConfirmUnlink] = useState(false)

  useEffect(() => {
    if (!backend) return
    void backend
      .radStatus()
      .then((status) => {
        dispatch({ type: 'RAD_STATUS', rad: status })
        setBaseUrl(status.base_url)
      })
      .catch(showError)
  }, [backend, dispatch, showError])

  async function act(action: () => Promise<RadSyncStatus>, done?: (status: RadSyncStatus) => void) {
    setBusy(true)
    try {
      const status = await action()
      dispatch({ type: 'RAD_STATUS', rad: status })
      done?.(status)
    } catch (error) {
      showError(error)
    } finally {
      setBusy(false)
    }
  }

  if (!rad || !backend) return null

  return (
    <div className="grid gap-4 lg:grid-cols-2">
      <GlassSurface className="flex flex-col gap-4 rounded-2xl p-5">
        <div className="flex items-center justify-between gap-3">
          <Badge tone={rad.linked ? 'success' : 'warning'}>
            {rad.linked ? t.account.radLinked : t.account.radNotLinked}
          </Badge>
          <Button
            variant="secondary"
            size="sm"
            loading={busy}
            disabled={!rad.linked}
            onClick={() =>
              void act(
                () => backend.radSyncNow(),
                (status) =>
                  toast.push({
                    title: t.account.syncDone,
                    description: `${status.sent ?? 0} ${t.account.syncSent}`,
                    tone: 'success',
                  }),
              )
            }
          >
            <RefreshCw className="size-4" aria-hidden />
            {t.account.syncNow}
          </Button>
        </div>
        {!rad.linked ? <p className="text-sm text-ink-muted">{t.account.radHowTo}</p> : null}
        <dl className="grid grid-cols-2 gap-4">
          <InfoRow label={t.account.radAccount} value={rad.account_email ?? '—'} />
          <InfoRow label={t.account.radServer} value={rad.base_url} />
          <InfoRow
            label={t.account.radTokenExpires}
            value={rad.token_expires_at ? formatDateTime(rad.token_expires_at) : '—'}
          />
          <InfoRow
            label={t.account.radLastSync}
            value={rad.last_sync_at ? formatDateTime(rad.last_sync_at) : t.account.radNever}
          />
          <InfoRow label={t.account.radSynced} value={rad.synced} />
          <InfoRow label={t.account.radPending} value={rad.pending} />
          <InfoRow label={t.account.radFailed} value={rad.failed} />
        </dl>
        {rad.last_error ? (
          <p role="alert" className="rounded-xl bg-warning-soft px-3 py-2 text-sm text-warning">
            {rad.last_error}
          </p>
        ) : null}
      </GlassSurface>

      {admin ? (
        <GlassSurface className="flex flex-col gap-4 rounded-2xl p-5">
          <form
            className="flex flex-wrap items-end gap-3"
            onSubmit={(event) => {
              event.preventDefault()
              void act(
                () => backend.radConfigure({ base_url: baseUrl }),
                () => toast.push({ title: t.account.saved, tone: 'success' }),
              )
            }}
          >
            <TextField
              label={t.account.radServer}
              value={baseUrl}
              onChange={(e) => setBaseUrl(e.target.value)}
              className="w-80"
            />
            <Button type="submit" variant="secondary" disabled={busy || baseUrl === rad.base_url}>
              {t.account.saveServer}
            </Button>
          </form>
          <LabeledSwitch
            label={t.account.syncSimulated}
            checked={rad.sync_simulated}
            disabled={busy}
            onChange={(checked) => void act(() => backend.radConfigure({ sync_simulated: checked }))}
          />
          <LabeledSwitch
            label={t.account.syncHistory}
            checked={rad.sync_history}
            disabled={busy}
            onChange={(checked) => void act(() => backend.radConfigure({ sync_history: checked }))}
          />
          {rad.failed > 0 ? (
            <Button
              variant="secondary"
              className="self-start"
              disabled={busy}
              onClick={() => void act(() => backend.radConfigure({ retry_failed: true }))}
            >
              <RefreshCw className="size-4" aria-hidden />
              {t.account.retryFailed}
            </Button>
          ) : null}
          <Button
            variant="danger"
            className="self-start"
            disabled={busy || !rad.linked}
            onClick={() => setConfirmUnlink(true)}
          >
            <Unlink className="size-4" aria-hidden />
            {t.account.unlink}
          </Button>
        </GlassSurface>
      ) : null}

      <Dialog
        open={confirmUnlink}
        onClose={() => setConfirmUnlink(false)}
        title={t.account.unlink}
        subtitle={t.account.unlinkDescription}
        icon={<Unlink aria-hidden />}
        footer={
          <>
            <Button variant="ghost" onClick={() => setConfirmUnlink(false)}>
              {t.account.cancel}
            </Button>
            <Button
              variant="danger"
              onClick={() => {
                setConfirmUnlink(false)
                void act(
                  () => backend.radUnlink(),
                  () => toast.push({ title: t.account.unlinked, tone: 'info' }),
                )
              }}
            >
              {t.account.unlink}
            </Button>
          </>
        }
      >
        <p className="text-sm text-ink-muted">{rad.account_email}</p>
      </Dialog>
    </div>
  )
}

function LabeledSwitch(props: { label: string; checked: boolean; disabled?: boolean; onChange: (checked: boolean) => void }) {
  return (
    <label className="flex items-center justify-between gap-4 text-sm text-ink">
      <span>{props.label}</span>
      <Switch {...props} />
    </label>
  )
}

/* --------------------------------- Usuários ---------------------------------- */

type UserChange = Partial<Pick<AuthUser, 'role' | 'active'>>

/** Conta RAD que tentou entrar e ainda não foi liberada por um administrador. */
function isPending(user: AuthUser): boolean {
  return user.source === 'rad' && !user.active && !user.last_login_at
}

function UsersPanel() {
  const { auth } = useAppState()
  const backend = getBackendClient()
  const toast = useToast()
  const showError = useErrorToast()
  const [users, setUsers] = useState<AuthUser[]>([])
  const [creating, setCreating] = useState(false)
  const [resetting, setResetting] = useState<AuthUser | null>(null)
  const [confirming, setConfirming] = useState<{ user: AuthUser; changes: UserChange } | null>(null)
  const pendingCount = users.filter(isPending).length

  const load = useCallback(() => {
    if (!backend) return
    void backend.listUsers().then((result) => setUsers(result.items)).catch(showError)
  }, [backend, showError])

  useEffect(load, [load])

  function update(user: AuthUser, changes: UserChange) {
    if (!backend) return
    void backend
      .updateUser(user.username, changes)
      .then(() => {
        toast.push({ title: t.account.updated, tone: 'success' })
        load()
      })
      .catch(showError)
  }

  const columns: ColumnDef<AuthUser>[] = [
    {
      key: 'name',
      header: t.account.name,
      sortValue: (u) => u.display_name,
      render: (u) => (
        <span className="flex flex-col">
          <span className="font-medium text-ink">
            {u.display_name}
            {u.username === auth.user?.username ? ` (${t.account.you})` : ''}
          </span>
          <span className="text-xs text-ink-muted">{u.username}</span>
        </span>
      ),
    },
    {
      key: 'role',
      header: t.account.role,
      sortValue: (u) => u.role,
      render: (u) => <Badge tone={u.role === 'admin' ? 'accent' : 'neutral'}>{roleLabel(u.role)}</Badge>,
    },
    {
      key: 'source',
      header: t.account.source,
      sortValue: (u) => u.source,
      render: (u) => (u.source === 'rad' ? t.account.sourceRad : t.account.sourceLocal),
    },
    {
      key: 'status',
      header: t.account.status,
      render: (u) => (
        <span className="flex flex-wrap gap-1.5">
          {isPending(u) ? (
            <Badge tone="warning">{t.account.pendingApproval}</Badge>
          ) : (
            <Badge tone={u.active ? 'success' : 'danger'}>{u.active ? t.account.active : t.account.inactive}</Badge>
          )}
          {u.must_change_password ? <Badge tone="warning">{t.account.mustChange}</Badge> : null}
        </span>
      ),
    },
    {
      key: 'last',
      header: t.account.lastLogin,
      sortValue: (u) => u.last_login_at ?? '',
      render: (u) => (u.last_login_at ? formatDateTime(u.last_login_at) : '—'),
    },
    {
      key: 'actions',
      header: t.account.actions,
      align: 'right',
      render: (u) =>
        u.username === auth.user?.username ? null : isPending(u) ? (
          <span className="flex justify-end">
            <Button size="sm" variant="secondary" onClick={() => update(u, { active: true })}>
              {t.account.approve}
            </Button>
          </span>
        ) : (
          <span className="flex justify-end gap-1.5">
            <Button
              size="sm"
              variant="ghost"
              onClick={() => setConfirming({ user: u, changes: { role: u.role === 'admin' ? 'operator' : 'admin' } })}
            >
              {u.role === 'admin' ? t.account.makeOperator : t.account.makeAdmin}
            </Button>
            <Button
              size="sm"
              variant="ghost"
              onClick={() =>
                u.active ? setConfirming({ user: u, changes: { active: false } }) : update(u, { active: true })
              }
            >
              {u.active ? t.account.deactivate : t.account.activate}
            </Button>
            {u.source === 'local' ? (
              <Button size="sm" variant="ghost" onClick={() => setResetting(u)}>
                {t.account.resetPassword}
              </Button>
            ) : null}
          </span>
        ),
    },
  ]

  return (
    <GlassSurface className="flex flex-col gap-4 rounded-2xl p-5">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="flex flex-col gap-1.5">
          <p className="text-sm text-ink-muted">{t.account.radUsersHint}</p>
          {pendingCount > 0 ? (
            <Badge tone="warning" className="self-start">
              {pendingCount} {t.account.pendingCount}
            </Badge>
          ) : null}
        </div>
        <Button variant="primary" onClick={() => setCreating(true)}>
          <UserPlus className="size-4" aria-hidden />
          {t.account.newUser}
        </Button>
      </div>
      <DataTable
        columns={columns}
        rows={users}
        keyExtractor={(u) => u.username}
        caption={t.account.usersCaption}
        initialSort={{ key: 'name', direction: 'asc' }}
      />
      <NewUserDialog
        open={creating}
        onClose={() => setCreating(false)}
        onCreated={() => {
          setCreating(false)
          load()
        }}
      />
      <ResetPasswordDialog user={resetting} onClose={() => setResetting(null)} />
      <Dialog
        open={confirming !== null}
        onClose={() => setConfirming(null)}
        title={
          confirming?.changes.active === false
            ? t.account.deactivate
            : confirming?.changes.role === 'admin'
              ? t.account.makeAdmin
              : t.account.makeOperator
        }
        subtitle={confirming?.user.display_name}
        icon={<ShieldCheck aria-hidden />}
        footer={
          <>
            <Button variant="ghost" onClick={() => setConfirming(null)}>
              {t.account.cancel}
            </Button>
            <Button
              variant={confirming?.changes.active === false ? 'danger' : 'primary'}
              onClick={() => {
                if (confirming) update(confirming.user, confirming.changes)
                setConfirming(null)
              }}
              data-autofocus
            >
              {t.account.confirm}
            </Button>
          </>
        }
      >
        <p className="text-sm text-ink-muted">
          {confirming?.changes.active === false ? t.account.confirmDeactivate : t.account.confirmRole}
        </p>
      </Dialog>
    </GlassSurface>
  )
}

function NewUserDialog({ open, onClose, onCreated }: { open: boolean; onClose: () => void; onCreated: () => void }) {
  const backend = getBackendClient()
  const toast = useToast()
  const showError = useErrorToast()
  const [form, setForm] = useState({ username: '', display_name: '', password: '', role: 'operator' as UserRole })
  const [busy, setBusy] = useState(false)

  useEffect(() => {
    if (open) setForm({ username: '', display_name: '', password: '', role: 'operator' })
  }, [open])

  async function submit() {
    if (!backend) return
    setBusy(true)
    try {
      await backend.createUser(form)
      toast.push({ title: t.account.created, tone: 'success' })
      onCreated()
    } catch (error) {
      showError(error)
    } finally {
      setBusy(false)
    }
  }

  return (
    <Dialog
      open={open}
      onClose={onClose}
      title={t.account.newUser}
      icon={<UserPlus aria-hidden />}
      footer={
        <>
          <Button variant="ghost" onClick={onClose}>
            {t.account.cancel}
          </Button>
          <Button variant="primary" loading={busy} onClick={() => void submit()}>
            {t.account.create}
          </Button>
        </>
      }
    >
      <form
        className="flex flex-col gap-4"
        onSubmit={(event) => {
          event.preventDefault()
          void submit()
        }}
      >
        <TextField
          label={t.account.name}
          required
          value={form.display_name}
          onChange={(e) => setForm({ ...form, display_name: e.target.value })}
          data-autofocus
        />
        <TextField
          label={t.account.username}
          required
          value={form.username}
          onChange={(e) => setForm({ ...form, username: e.target.value.toLowerCase() })}
          hint={t.account.usernameHint}
          autoComplete="off"
        />
        <PasswordField
          label={t.account.temporaryPassword}
          required
          value={form.password}
          onChange={(e) => setForm({ ...form, password: e.target.value })}
          hint={t.auth.passwordRule}
          autoComplete="new-password"
        />
        <Select
          label={t.account.role}
          value={form.role}
          onChange={(e) => setForm({ ...form, role: e.target.value as UserRole })}
          options={[
            { value: 'operator', label: t.account.operator },
            { value: 'admin', label: t.account.admin },
          ]}
        />
        <button type="submit" className="sr-only" tabIndex={-1} aria-hidden>
          {t.account.create}
        </button>
      </form>
    </Dialog>
  )
}

function ResetPasswordDialog({ user, onClose }: { user: AuthUser | null; onClose: () => void }) {
  const backend = getBackendClient()
  const toast = useToast()
  const showError = useErrorToast()
  const [password, setPassword] = useState('')
  const [busy, setBusy] = useState(false)

  useEffect(() => setPassword(''), [user])

  async function submit() {
    if (!backend || !user) return
    setBusy(true)
    try {
      await backend.resetUserPassword(user.username, password)
      toast.push({ title: t.account.resetDone, tone: 'success' })
      onClose()
    } catch (error) {
      showError(error)
    } finally {
      setBusy(false)
    }
  }

  return (
    <Dialog
      open={user !== null}
      onClose={onClose}
      title={t.account.resetPassword}
      subtitle={user?.display_name}
      icon={<ShieldCheck aria-hidden />}
      footer={
        <>
          <Button variant="ghost" onClick={onClose}>
            {t.account.cancel}
          </Button>
          <Button variant="primary" loading={busy} onClick={() => void submit()}>
            {t.account.resetPassword}
          </Button>
        </>
      }
    >
      <PasswordField
        label={t.account.temporaryPassword}
        required
        value={password}
        onChange={(e) => setPassword(e.target.value)}
        hint={t.auth.passwordRule}
        autoComplete="new-password"
        data-autofocus
      />
    </Dialog>
  )
}
