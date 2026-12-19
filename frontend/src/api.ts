export type State = 'running' | 'degraded' | 'down' | 'stopped' | 'missing' | 'unknown' | 'external'

export interface App {
  id: string
  name: string
  description: string
  url: string
  group: string
  accent: string
  glyph: string
  namespace: string | null
  deployment: string | null
  state: State
  version: string | null
  image: string | null
  ready: number
  replicas: number
  since: string | null
  message: string | null
}

export interface Me {
  sub: string
  name: string
  username: string
  email: string | null
  open: boolean
}

export interface Options {
  heimdall: boolean
  open: boolean
  issuer: string
}

export class HttpError extends Error {
  status: number
  constructor(status: number, message: string) {
    super(message)
    this.status = status
  }
}

async function get<T>(path: string): Promise<T> {
  const res = await fetch(path, { credentials: 'same-origin', headers: { Accept: 'application/json' } })
  if (!res.ok) {
    const body = await res.json().catch(() => ({}))
    throw new HttpError(res.status, body.message ?? `HTTP ${res.status}`)
  }
  return res.json()
}

function cookie(name: string): string | null {
  const hit = document.cookie.split('; ').find((c) => c.startsWith(name + '='))
  return hit ? decodeURIComponent(hit.slice(name.length + 1)) : null
}

/** POST with the CSRF double-submit token (the XSRF-TOKEN cookie echoed in X-XSRF-TOKEN). */
async function post(path: string): Promise<void> {
  if (!cookie('XSRF-TOKEN')) await get('/api/auth/csrf')
  const res = await fetch(path, {
    method: 'POST',
    credentials: 'same-origin',
    headers: { 'X-XSRF-TOKEN': cookie('XSRF-TOKEN') ?? '' },
  })
  if (!res.ok) throw new HttpError(res.status, `HTTP ${res.status}`)
}

export const api = {
  options: () => get<Options>('/api/auth/options'),
  me: () => get<Me>('/api/auth/me'),
  apps: () => get<App[]>('/api/apps'),
  logout: () => post('/api/auth/logout'),
}

/**
 * Whether the browser can reach the app's address at all (for kind: is its port-forward running?). A no-cors
 * request cannot read the answer, but it fails only when nothing listens there.
 */
export async function reachable(url: string): Promise<boolean> {
  const ctrl = new AbortController()
  const timer = window.setTimeout(() => ctrl.abort(), 3000)
  try {
    await fetch(url, { mode: 'no-cors', cache: 'no-store', signal: ctrl.signal, credentials: 'omit' })
    return true
  } catch {
    return false
  } finally {
    window.clearTimeout(timer)
  }
}
