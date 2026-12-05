import { useSessionStore } from './stores/session'

type Envelope<T> = { message?: string; data?: T; retryAfterMs?: number }
const apiBase = (import.meta.env.VITE_API_BASE_URL || '').trim().replace(/\/$/, '')

/** Android's bundled WebView must use an absolute HTTPS API endpoint. */
export function apiUrl(path: string): string {
  const apiPath = path.startsWith('/api/') ? path : `/api/v1${path}`
  return apiBase ? `${apiBase}${apiPath}` : apiPath
}

export function installApiBase() {
  if (!apiBase) return
  const nativeFetch = window.fetch.bind(window)
  window.fetch = ((input: RequestInfo | URL, init?: RequestInit) => {
    if (typeof input === 'string' && input.startsWith('/api/')) return nativeFetch(apiUrl(input), init)
    return nativeFetch(input, init)
  }) as typeof window.fetch
}

export class ApiError extends Error {
  constructor(message: string, public readonly status: number, public readonly retryAfterMs?: number) { super(message) }
}

export async function productApi<T>(path: string, options: RequestInit = {}): Promise<T> {
  const session = useSessionStore()
  const headers = new Headers(options.headers)
  if (options.body && !(options.body instanceof FormData) && !headers.has('Content-Type')) headers.set('Content-Type', 'application/json')
  if (session.token) headers.set('Authorization', `Bearer ${session.token}`)
  const response = await fetch(apiUrl(path), { ...options, headers })
  const result = response.status === 204 ? undefined : await response.json() as Envelope<T> | undefined
  if (!response.ok) {
    if (response.status === 401) session.clear()
    const retryAfterMs = result?.retryAfterMs ?? (result?.data as { retryAfterMs?: number } | undefined)?.retryAfterMs
    throw new ApiError(result?.message || '请求失败，请稍后重试', response.status, retryAfterMs)
  }
  return result?.data as T
}

/** Fetches a private file with the same bearer-token protection as product data. */
export async function productBlob(path: string, options: RequestInit = {}): Promise<Blob> {
  const session = useSessionStore()
  const headers = new Headers(options.headers)
  if (session.token) headers.set('Authorization', `Bearer ${session.token}`)
  const response = await fetch(apiUrl(path), { ...options, headers })
  if (!response.ok) {
    if (response.status === 401) session.clear()
    throw new ApiError('图片暂时无法读取', response.status)
  }
  return response.blob()
}
