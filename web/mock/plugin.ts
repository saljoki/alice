import { readFileSync } from 'node:fs'
import type { IncomingMessage, ServerResponse } from 'node:http'
import type { Connect, Plugin } from 'vite'
import { parse } from 'yaml'
import { answer, setHelpContent } from './api.ts'
import { type Preset, presets, type State, stateFor } from './state.ts'

/**
 * The whole API contract in memory, so that screens can be built without the backend and tested in states that are hard
 * to reach on it: delays, failures and presets. The journeys in e2e-backend run against the real one.
 * Every browser (and every Playwright test) has its own state, kept under the cookie MOCK.
 */
const states = new Map<string, State>()

const cookies = (request: IncomingMessage): Record<string, string> =>
  Object.fromEntries((request.headers.cookie ?? '').split('; ').map((entry) => entry.split('=') as [string, string]))

const readBody = async (request: IncomingMessage): Promise<unknown> => {
  const chunks: Buffer[] = []
  for await (const chunk of request) chunks.push(chunk as Buffer)
  const text = Buffer.concat(chunks).toString('utf8')
  return text === '' ? undefined : JSON.parse(text)
}

const send = (response: ServerResponse, status: number, body?: unknown) => {
  response.statusCode = status
  response.setHeader('Cache-Control', 'no-store')
  if (body === undefined) return response.end()
  response.setHeader('Content-Type', status >= 400 ? 'application/problem+json' : 'application/json')
  response.end(JSON.stringify(body))
}

/** `?mock=offer` starts from a preset. `&mock-delay=2000` slows every call down, `&mock-fail=/plan` breaks matching ones. */
function choosePreset(url: URL, response: ServerResponse): boolean {
  const preset = url.searchParams.get('mock')
  if (preset === null) return false
  if (!(preset in presets)) {
    response.statusCode = 400
    response.setHeader('Content-Type', 'text/plain; charset=utf-8')
    response.end(`Unknown preset. Choose one of:\n\n${Object.entries(presets).map(([name, what]) => `${name}: ${what}`).join('\n')}\n`)
    return true
  }
  const id = crypto.randomUUID()
  states.set(id, stateFor(preset as Preset))
  const delay = url.searchParams.get('mock-delay') ?? ''
  const fail = encodeURIComponent(url.searchParams.get('mock-fail') ?? '')
  for (const name of ['mock', 'mock-delay', 'mock-fail']) url.searchParams.delete(name)
  response.setHeader('Set-Cookie', [`MOCK=${id}; Path=/`, `MOCK-DELAY=${delay}; Path=/`, `MOCK-FAIL=${fail}; Path=/`])
  response.setHeader('Location', url.pathname + url.search)
  response.statusCode = 302
  response.end()
  return true
}

const middleware: Connect.NextHandleFunction = (request, response, next) => {
  const url = new URL(request.url ?? '/', 'http://localhost')
  if (!url.pathname.startsWith('/api/')) {
    if (!choosePreset(url, response)) next()
    return
  }
  const handle = async () => {
    const cookie = cookies(request)
    const id = cookie.MOCK && states.has(cookie.MOCK) ? cookie.MOCK : crypto.randomUUID()
    const state = states.get(id) ?? stateFor('signed-out')
    states.set(id, state)
    const set = [`MOCK=${id}; Path=/`]
    if (!cookie['XSRF-TOKEN']) set.push(`XSRF-TOKEN=${crypto.randomUUID()}; Path=/`)
    response.setHeader('Set-Cookie', set)

    const path = url.pathname.slice('/api'.length)
    if (cookie['MOCK-DELAY']) await new Promise((resolve) => setTimeout(resolve, Number(cookie['MOCK-DELAY'])))
    const fail = decodeURIComponent(cookie['MOCK-FAIL'] ?? '')
    if (fail !== '' && path.startsWith(fail)) return send(response, 500)
    const method = request.method ?? 'GET'
    const body = await readBody(request)
    if (method !== 'GET' && (!cookie['XSRF-TOKEN'] || request.headers['x-xsrf-token'] !== cookie['XSRF-TOKEN'])) {
      return send(response, 403)
    }
    const result = answer(state, method, path, url.searchParams, body)
    send(response, result.status, result.body)
  }
  handle().catch(next)
}

export function mockApi(): Plugin {
  setHelpContent(parse(readFileSync(new URL('../../config/safety.yaml', import.meta.url), 'utf8')))
  return {
    name: 'alice-mock-api',
    configureServer: (server) => void server.middlewares.use(middleware),
    configurePreviewServer: (server) => void server.middlewares.use(middleware),
  }
}
