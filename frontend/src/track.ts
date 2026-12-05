import { useSessionStore } from './stores/session'

type Meta = Record<string, string | number | boolean | null | undefined>
const EVENT = /^[A-Z][A-Z0-9_]{2,63}$/

function post(path: string, payload: string, token: string) {
  const headers: Record<string, string> = { 'Content-Type': 'application/json' }
  if (token) headers.Authorization = `Bearer ${token}`
  try {
    void fetch(`/api/v1${path}`, { method: 'POST', headers, body: payload, keepalive: true }).catch(() => undefined)
  } catch {
    // Analytics must never interrupt a user action.
  }
}

export function track(name: string, meta?: Meta) {
  if (!EVENT.test(name)) return
  const session = useSessionStore()
  post('/events', JSON.stringify({ name, path: window.location.pathname, meta }), session.token)
}

/** Public shared-plan view; the token never leaves the browser. */
export function trackShareView() {
  post('/events/share-view', JSON.stringify({ name: 'SHARE_VIEW' }), '')
}
