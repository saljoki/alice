/** Everything that talks HTTP. Framework-free, so that the mobile app can use it later. */

/** The stable codes a screen can act on. Anything else is shown as a general error. */
export type ProblemCode =
  | 'offline'
  | 'signed_out'
  | 'consent_required'
  | 'account_locked'
  | 'fresh_sign_in_required'
  | 'not_found'
  | 'too_many_requests'
  | 'invalid_code'
  | 'invalid_signup_token'
  | 'invalid_date'
  | 'email_in_use'
  | 'session_locked'
  | 'programme_paused'
  | 'under_18'
  | 'unanswered'
  | 'invalid_request'
  | 'unknown'

const knownCodes: ReadonlySet<string> = new Set<ProblemCode>([
  'offline', 'signed_out', 'consent_required', 'account_locked', 'fresh_sign_in_required', 'not_found',
  'too_many_requests', 'invalid_code', 'invalid_signup_token', 'invalid_date', 'email_in_use', 'session_locked', 'programme_paused', 'under_18', 'unanswered',
  'invalid_request', 'unknown',
])

export class ApiProblem extends Error {
  readonly status: number
  readonly code: ProblemCode
  /** The code as sent, for logs and for codes this client doesn't know yet. */
  readonly rawCode: string
  /** Item IDs, only with `unanswered`. */
  readonly missing: string[]

  constructor(status: number, rawCode: string, missing: string[] = []) {
    super(`${status} ${rawCode}`)
    this.name = 'ApiProblem'
    this.status = status
    this.rawCode = rawCode
    this.code = knownCodes.has(rawCode) ? (rawCode as ProblemCode) : 'unknown'
    this.missing = missing
  }

  /** Worth trying again without the user changing anything. */
  get temporary(): boolean {
    return this.code === 'offline' || this.status === 502 || this.status === 503 || this.status === 504
  }
}

export const hasCode = (error: unknown, ...codes: ProblemCode[]): boolean =>
  error instanceof ApiProblem && codes.includes(error.code)

const codeWithoutBody = (status: number): string => {
  switch (status) {
    case 400:
      return 'invalid_request'
    case 401:
      return 'signed_out'
    case 404:
      return 'not_found'
    case 429:
      return 'too_many_requests'
    default:
      return 'unknown'
  }
}

async function problemFrom(response: Response): Promise<ApiProblem> {
  const body = (await response.json().catch(() => null)) as { code?: unknown; missing?: unknown } | null
  const code = typeof body?.code === 'string' ? body.code : codeWithoutBody(response.status)
  const missing = Array.isArray(body?.missing) ? body.missing.filter((id) => typeof id === 'string') : []
  return new ApiProblem(response.status, code, missing)
}

export type Method = 'GET' | 'POST' | 'PUT'
export type RequestOptions = { body?: unknown; keepalive?: boolean }

const wait = (milliseconds: number) => new Promise<void>((resolve) => setTimeout(resolve, milliseconds))

const csrfToken = (): string | null => {
  const cookie = document.cookie.split('; ').find((entry) => entry.startsWith('XSRF-TOKEN='))
  return cookie ? decodeURIComponent(cookie.slice('XSRF-TOKEN='.length)) : null
}

async function send(method: Method, path: string, options: RequestOptions): Promise<Response> {
  const headers: Record<string, string> = { Accept: 'application/json, application/problem+json' }
  if (options.body !== undefined) headers['Content-Type'] = 'application/json'
  if (method !== 'GET') {
    // The session endpoint sets the cookie. A first visit straight to a form may not have it yet.
    if (!csrfToken()) await fetch('/api/auth/session', { credentials: 'same-origin' }).catch(() => null)
    headers['X-XSRF-TOKEN'] = csrfToken() ?? ''
  }
  try {
    return await fetch(path, {
      method,
      headers,
      credentials: 'same-origin',
      cache: 'no-store',
      keepalive: options.keepalive ?? false,
      body: options.body === undefined ? null : JSON.stringify(options.body),
    })
  } catch {
    throw new ApiProblem(0, 'offline')
  }
}

/** Waits before the second and third attempt. Only reads are repeated: a repeated write is the caller's decision. */
const retryAfter = [400, 1200]

export async function request<T>(method: Method, path: string, options: RequestOptions = {}): Promise<T> {
  for (let attempt = 0; ; attempt++) {
    try {
      const response = await send(method, path, options)
      if (!response.ok) throw await problemFrom(response)
      const text = await response.text()
      return (text === '' ? undefined : JSON.parse(text)) as T
    } catch (error) {
      const pause = method === 'GET' ? retryAfter[attempt] : undefined
      if (pause === undefined || !(error instanceof ApiProblem) || !error.temporary) throw error
      await wait(pause)
    }
  }
}

/** The same as {@link request}, for a file the user keeps. */
export async function download(path: string): Promise<Blob> {
  const response = await send('GET', path, {})
  if (!response.ok) throw await problemFrom(response)
  return response.blob()
}
