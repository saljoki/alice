import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiProblem, request } from './client.ts'

const json = (status: number, body: unknown) => new Response(JSON.stringify(body), { status })
const network = vi.fn<typeof fetch>()

beforeEach(() => {
  vi.useFakeTimers()
  vi.stubGlobal('fetch', network)
  document.cookie = 'XSRF-TOKEN=abc%3D'
})
afterEach(() => {
  network.mockReset()
  vi.unstubAllGlobals()
  vi.useRealTimers()
  document.cookie = 'XSRF-TOKEN=; expires=Thu, 01 Jan 1970 00:00:00 GMT'
})

const settle = async <T>(call: Promise<T>): Promise<T | unknown> => {
  const result = call.catch((error: unknown) => error)
  await vi.runAllTimersAsync()
  return result
}

describe('request', () => {
  it('repeats a read that failed on the way', async () => {
    network.mockRejectedValueOnce(new TypeError()).mockResolvedValueOnce(json(503, {})).mockResolvedValueOnce(json(200, { a: 1 }))
    expect(await settle(request('GET', '/api/me'))).toEqual({ a: 1 })
    expect(network).toHaveBeenCalledTimes(3)
  })
  it('gives up after the third try', async () => {
    network.mockRejectedValue(new TypeError())
    expect(await settle(request('GET', '/api/me'))).toMatchObject({ code: 'offline' })
    expect(network).toHaveBeenCalledTimes(3)
  })
  it('never repeats a write or a refusal', async () => {
    network.mockRejectedValueOnce(new TypeError())
    expect(await settle(request('POST', '/api/account'))).toMatchObject({ code: 'offline' })
    network.mockResolvedValueOnce(new Response(null, { status: 404 }))
    expect(await settle(request('GET', '/api/me'))).toMatchObject({ code: 'not_found' })
    expect(network).toHaveBeenCalledTimes(2)
  })
  it('sends the CSRF token with writes only', async () => {
    network.mockImplementation(async () => new Response(null, { status: 204 }))
    await settle(request('GET', '/api/me'))
    await settle(request('PUT', '/api/profile', { body: { daysPerWeek: 3 } }))
    expect(network.mock.calls[0]?.[1]?.headers).not.toHaveProperty('X-XSRF-TOKEN')
    expect(network.mock.calls[1]?.[1]?.headers).toMatchObject({ 'X-XSRF-TOKEN': 'abc=' })
  })
  it('gets a CSRF token first when there is none', async () => {
    document.cookie = 'XSRF-TOKEN=; expires=Thu, 01 Jan 1970 00:00:00 GMT'
    network.mockImplementation(async (url) => {
      if (url === '/api/auth/session') document.cookie = 'XSRF-TOKEN=fresh'
      return new Response(null, { status: 204 })
    })
    await settle(request('POST', '/api/auth/code', { body: {} }))
    expect(network.mock.calls.map(([url]) => url)).toEqual(['/api/auth/session', '/api/auth/code'])
    expect(network.mock.calls[1]?.[1]?.headers).toMatchObject({ 'X-XSRF-TOKEN': 'fresh' })
  })
  it('passes on the code and the missing items', async () => {
    network.mockResolvedValueOnce(json(422, { code: 'unanswered', missing: ['a', 'b'] }))
    const problem = await settle(request('POST', '/api/x'))
    expect(problem).toBeInstanceOf(ApiProblem)
    expect(problem).toMatchObject({ status: 422, code: 'unanswered', missing: ['a', 'b'] })
  })
  it('knows a 401 has no body, and keeps an unknown code', async () => {
    network.mockResolvedValueOnce(new Response(null, { status: 401 }))
    expect(await settle(request('GET', '/api/me'))).toMatchObject({ code: 'signed_out' })
    network.mockResolvedValueOnce(json(409, { code: 'brand_new' }))
    expect(await settle(request('GET', '/api/me'))).toMatchObject({ code: 'unknown', message: '409 brand_new' })
  })
})
