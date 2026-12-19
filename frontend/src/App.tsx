import { useCallback, useEffect, useMemo, useRef, useState } from 'react'
import { api, HttpError, reachable, type App as PortalApp, type Me, type Options, type State } from './api'
import { ThemeSwitch } from './theme'

const REFRESH_MS = 15_000

export default function App() {
  const [me, setMe] = useState<Me | null | undefined>(undefined)
  const [options, setOptions] = useState<Options | null>(null)

  useEffect(() => {
    api.options().then(setOptions).catch(() => setOptions({ heimdall: false, open: false, issuer: '' }))
    api
      .me()
      .then(setMe)
      .catch(() => setMe(null))
  }, [])

  if (me === undefined) return <div className="boot"><Mandala size={56} spin /></div>
  if (me === null) return <SignIn options={options} />
  return <Portal me={me} onSignedOut={() => setMe(null)} />
}

/* ---------------------------------------------------------------- sign-in */

const SIGNIN_MESSAGES: Record<string, string> = {
  failed: 'Signing in with Heimdall did not work. Try again.',
  cancelled: 'You cancelled at Heimdall.',
  'not-allowed': 'Your Heimdall account is not allowed into Sanctum. Ask an admin to add your account id:',
}

function SignIn({ options }: { options: Options | null }) {
  const params = new URLSearchParams(window.location.search)
  const code = params.get('signin')
  const sub = params.get('sub')
  return (
    <main className="signin">
      <div className="signin-card">
        <Mandala size={84} spin />
        <h1>Sanctum</h1>
        <p className="muted">Every app of the suite, behind one door.</p>
        {code && (
          <div className="notice" role="alert">
            {SIGNIN_MESSAGES[code] ?? 'Sign-in did not work.'}
            {code === 'not-allowed' && sub && <code>{sub}</code>}
          </div>
        )}
        {options?.heimdall ? (
          <a className="btn primary wide" href="/oauth2/authorization/heimdall">
            <HeimdallIcon /> Sign in with Heimdall
          </a>
        ) : (
          <p className="notice">No sign-in is configured on this server.</p>
        )}
      </div>
    </main>
  )
}

/* ---------------------------------------------------------------- portal */

type Filter = 'all' | 'infra' | 'product'

function Portal({ me, onSignedOut }: { me: Me; onSignedOut: () => void }) {
  const [apps, setApps] = useState<PortalApp[] | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [loading, setLoading] = useState(false)
  const [links, setLinks] = useState<Record<string, boolean>>({})
  const [filter, setFilter] = useState<Filter>('all')
  const [query, setQuery] = useState('')
  const search = useRef<HTMLInputElement>(null)

  const load = useCallback(async () => {
    setLoading(true)
    try {
      const list = await api.apps()
      setApps(list)
      setError(null)
      // Is each address reachable from this browser (in kind: is the port-forward running)?
      list.forEach((a) => reachable(a.url).then((ok) => setLinks((l) => (l[a.id] === ok ? l : { ...l, [a.id]: ok }))))
    } catch (e) {
      if (e instanceof HttpError && e.status === 401) onSignedOut()
      else setError(e instanceof Error ? e.message : String(e))
    } finally {
      setLoading(false)
    }
  }, [onSignedOut])

  useEffect(() => {
    load()
    const t = window.setInterval(load, REFRESH_MS)
    return () => window.clearInterval(t)
  }, [load])

  // "/" focuses the search, as in the other consoles.
  useEffect(() => {
    const onKey = (e: KeyboardEvent) => {
      if (e.key === '/' && document.activeElement?.tagName !== 'INPUT') {
        e.preventDefault()
        search.current?.focus()
      }
    }
    window.addEventListener('keydown', onKey)
    return () => window.removeEventListener('keydown', onKey)
  }, [])

  const shown = useMemo(() => {
    const q = query.trim().toLowerCase()
    return (apps ?? []).filter(
      (a) =>
        (filter === 'all' || a.group === filter) &&
        (!q || `${a.name} ${a.description} ${a.id}`.toLowerCase().includes(q)),
    )
  }, [apps, filter, query])

  const count = (g: Filter) => (apps ?? []).filter((a) => g === 'all' || a.group === g).length
  const running = (apps ?? []).filter((a) => a.state === 'running').length

  return (
    <div className="shell">
      <header className="topbar">
        <div className="brand">
          <Mandala size={26} />
          <span className="brand-name">Sanctum</span>
          <span className="brand-tag">one door to every app</span>
        </div>
        <div className="search">
          <SearchIcon />
          <input
            ref={search}
            value={query}
            onChange={(e) => setQuery(e.target.value)}
            placeholder="Find an app"
            aria-label="Find an app"
          />
          <kbd>/</kbd>
        </div>
        <div className="chips" role="tablist" aria-label="Group">
          {(['all', 'infra', 'product'] as Filter[]).map((g) => (
            <button
              key={g}
              role="tab"
              aria-selected={filter === g}
              className={filter === g ? 'chip on' : 'chip'}
              onClick={() => setFilter(g)}
            >
              {g === 'all' ? 'All' : g === 'infra' ? 'Infra' : 'Product'}
              <span className="chip-count">{count(g)}</span>
            </button>
          ))}
        </div>
        <div className="topbar-right">
          {apps && (
            <span className={`summary ${running === apps.length ? 'ok' : 'warn'}`} title="Apps with all replicas ready">
              <span className="dot" /> {running}/{apps.length} running
            </span>
          )}
          <button className="icon-btn" onClick={load} title="Refresh" aria-label="Refresh" disabled={loading}>
            <RefreshIcon spinning={loading} />
          </button>
          <ProfileMenu me={me} onSignedOut={onSignedOut} />
        </div>
      </header>

      {me.open && <div className="banner">Development mode: no sign-in (SANCTUM_OPEN=true).</div>}
      {error && <div className="banner error">Cannot load the apps: {error}</div>}

      <main className="grid" aria-busy={apps === null}>
        {apps === null
          ? Array.from({ length: 6 }, (_, i) => <div key={i} className="card skeleton" />)
          : shown.map((a) => <AppCard key={a.id} app={a} reachable={links[a.id]} />)}
        {apps !== null && shown.length === 0 && <p className="empty muted">No app matches “{query}”.</p>}
      </main>
    </div>
  )
}

/* ---------------------------------------------------------------- card */

const STATE_LABEL: Record<State, string> = {
  running: 'Running',
  degraded: 'Degraded',
  down: 'Down',
  stopped: 'Stopped',
  missing: 'Not deployed',
  unknown: 'Unknown',
  external: 'External',
}

function open(app: PortalApp) {
  // A window of its own (not a tab), and no window.opener: the app cannot reach back into Sanctum.
  const w = Math.min(1600, window.screen.availWidth - 80)
  const h = Math.min(1000, window.screen.availHeight - 80)
  window.open(app.url, '_blank', `noopener,noreferrer,popup,width=${w},height=${h}`)
}

function AppCard({ app, reachable }: { app: PortalApp; reachable: boolean | undefined }) {
  const dim = app.state === 'stopped' || app.state === 'missing'
  const replicas = app.replicas > 0 ? ` ${app.ready}/${app.replicas}` : ''
  const offline = reachable === false
  const title = [
    `Open ${app.name} in a new window`,
    app.image && `image ${app.image}`,
    app.message,
    offline && `${app.url} does not answer from this browser (port-forward not running?)`,
  ]
    .filter(Boolean)
    .join('\n')
  return (
    <a
      className={`card state-${app.state}${dim ? ' dim' : ''}`}
      href={app.url}
      target="_blank"
      rel="noopener noreferrer"
      title={title}
      style={{ '--accent': app.accent } as React.CSSProperties}
      onClick={(e) => {
        // Plain click: a new window. Ctrl/Cmd/middle click keep the browser's own new-tab behaviour.
        if (e.button === 0 && !e.metaKey && !e.ctrlKey && !e.shiftKey && !e.altKey) {
          e.preventDefault()
          open(app)
        }
      }}
    >
      <span className="card-rings" aria-hidden />
      <span className="card-shine" aria-hidden />

      <span className="card-top">
        <span>
          <span className="card-name">{app.name}</span>
          <span className="card-group">{app.group}</span>
        </span>
        <span className={`pill pill-${app.state}`}>
          <span className="dot" />
          {STATE_LABEL[app.state]}
          {replicas}
        </span>
      </span>

      <span className="card-mid">
        <Chip />
        <Contactless />
        {offline && <span className="offline">no answer at {new URL(app.url).host}</span>}
      </span>

      <span className="card-desc">{app.description}</span>

      <span className="card-bottom">
        <span className="card-fields">
          <span className="field">
            <span className="field-label">Version</span>
            <span className="card-version">{app.version ? `v${app.version}` : '—'}</span>
          </span>
          <span className="field">
            <span className="field-label">{app.since ? 'Up since' : 'Address'}</span>
            <span className="field-value">{app.since ? since(app.since) : new URL(app.url).host}</span>
          </span>
        </span>
        <span className="glyph" aria-hidden>
          <span className="glyph-ring" />
          <span className="glyph-text">{app.glyph}</span>
        </span>
      </span>
    </a>
  )
}

function since(iso: string): string {
  const ms = Date.now() - new Date(iso).getTime()
  const m = Math.floor(ms / 60000)
  if (m < 1) return 'just now'
  if (m < 60) return `${m}m ago`
  const h = Math.floor(m / 60)
  if (h < 48) return `${h}h ${m % 60}m ago`
  return new Date(iso).toLocaleDateString(undefined, { day: 'numeric', month: 'short' })
}

/* ---------------------------------------------------------------- profile menu */

function ProfileMenu({ me, onSignedOut }: { me: Me; onSignedOut: () => void }) {
  const [open, setOpen] = useState(false)
  const ref = useRef<HTMLDivElement>(null)

  useEffect(() => {
    if (!open) return
    const onDown = (e: MouseEvent) => ref.current && !ref.current.contains(e.target as Node) && setOpen(false)
    const onKey = (e: KeyboardEvent) => e.key === 'Escape' && setOpen(false)
    document.addEventListener('mousedown', onDown)
    document.addEventListener('keydown', onKey)
    return () => {
      document.removeEventListener('mousedown', onDown)
      document.removeEventListener('keydown', onKey)
    }
  }, [open])

  const initials = me.name
    .split(/\s+/)
    .map((p) => p[0])
    .join('')
    .slice(0, 2)
    .toUpperCase()

  const signOut = async () => {
    await api.logout().catch(() => undefined)
    window.history.replaceState(null, '', '/')
    onSignedOut()
  }

  return (
    <div className="profile" ref={ref}>
      <button className="avatar-btn" onClick={() => setOpen((o) => !o)} aria-haspopup="menu" aria-expanded={open} title={me.name}>
        <span className="avatar">{initials}</span>
      </button>
      {open && (
        <div className="menu" role="menu">
          <div className="menu-head">
            <span className="avatar big">{initials}</span>
            <span>
              <span className="menu-name">{me.name}</span>
              <span className="menu-caption">{me.email ?? (me.open ? 'no sign-in (development)' : me.username)}</span>
            </span>
          </div>
          <div className="menu-row">
            <ThemeSwitch />
          </div>
          {!me.open && (
            <button className="menu-item" role="menuitem" onClick={signOut}>
              <SignOutIcon /> Sign out
              <span className="menu-hint">Sanctum only; Heimdall stays signed in</span>
            </button>
          )}
        </div>
      )}
    </div>
  )
}

/* ---------------------------------------------------------------- icons */

/** Sanctum's mark: two rings and an eye, after the Eye of Agamotto. */
function Mandala({ size, spin = false }: { size: number; spin?: boolean }) {
  return (
    <svg className={spin ? 'mandala spin' : 'mandala'} width={size} height={size} viewBox="0 0 32 32" aria-hidden>
      <circle cx="16" cy="16" r="14" fill="none" stroke="currentColor" strokeWidth="1.4" className="ring-a" />
      <circle cx="16" cy="16" r="10" fill="none" stroke="currentColor" strokeWidth="1.1" strokeDasharray="2.2 1.8" className="ring-b" />
      <path d="M8.5 16c2.2-3.4 4.7-5 7.5-5s5.3 1.6 7.5 5c-2.2 3.4-4.7 5-7.5 5s-5.3-1.6-7.5-5z" fill="currentColor" />
      <circle cx="16" cy="16" r="2.3" fill="var(--bg)" />
    </svg>
  )
}

function Chip() {
  return (
    <svg className="emv" width="40" height="30" viewBox="0 0 40 30" aria-hidden>
      <rect x="0.5" y="0.5" width="39" height="29" rx="5" />
      <path d="M0.5 10h11M0.5 20h11M28.5 10h11M28.5 20h11M11.5 0.5v29M28.5 0.5v29M11.5 15h17" />
    </svg>
  )
}

function Contactless() {
  return (
    <svg className="contactless" width="20" height="20" viewBox="0 0 24 24" aria-hidden>
      <path d="M8 7.5a6 6 0 0 1 0 9M11.5 5a10 10 0 0 1 0 14M15 2.5a14 14 0 0 1 0 19" />
    </svg>
  )
}

const stroke = { fill: 'none', stroke: 'currentColor', strokeWidth: 2, strokeLinecap: 'round' as const, strokeLinejoin: 'round' as const }

function SearchIcon() {
  return (
    <svg width="14" height="14" viewBox="0 0 24 24" {...stroke} aria-hidden>
      <circle cx="11" cy="11" r="7" />
      <path d="m20 20-3.5-3.5" />
    </svg>
  )
}

function RefreshIcon({ spinning }: { spinning: boolean }) {
  return (
    <svg className={spinning ? 'spin' : ''} width="15" height="15" viewBox="0 0 24 24" {...stroke} aria-hidden>
      <path d="M21 12a9 9 0 1 1-2.6-6.4M21 4v5h-5" />
    </svg>
  )
}

function SignOutIcon() {
  return (
    <svg width="14" height="14" viewBox="0 0 24 24" {...stroke} aria-hidden>
      <path d="M15 4h4a1 1 0 0 1 1 1v14a1 1 0 0 1-1 1h-4M10 17l5-5-5-5M15 12H3" />
    </svg>
  )
}

function HeimdallIcon() {
  return (
    <svg width="16" height="16" viewBox="0 0 24 24" {...stroke} aria-hidden>
      <path d="M12 3 4 6v6c0 4.5 3.4 8.3 8 9 4.6-.7 8-4.5 8-9V6l-8-3z" />
      <path d="m9 12 2 2 4-4" />
    </svg>
  )
}
