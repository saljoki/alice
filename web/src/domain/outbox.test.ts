import { beforeEach, expect, it, vi } from 'vitest'
import { ApiProblem } from '../api/client.ts'
import { forgetWaiting, outbox } from './outbox.ts'

const post = vi.fn<(entry: { id: string }) => Promise<void>>()
const box = outbox('test', post)
const waiting = () => (JSON.parse(localStorage.getItem('test') ?? '[]') as { entry: { id: string } }[]).map(({ entry }) => entry.id)

beforeEach(() => {
  localStorage.clear()
  post.mockReset().mockResolvedValue(undefined)
})

it.each([
  [401, 'signed_out'],
  [403, 'invalid_csrf_token'],
  [0, 'offline'],
  [500, 'unknown'],
])('keeps an entry after %i %s, which says nothing about the entry', async (status, code) => {
  post.mockRejectedValueOnce(new ApiProblem(status, code))
  box.put({ id: 'a' }, 'me')
  await box.send('me')
  expect(waiting()).toEqual(['a'])
  await box.send('me')
  expect(post).toHaveBeenCalledTimes(2)
  expect(waiting()).toEqual([])
})

it.each([
  [400, 'invalid_request'],
  [403, 'consent_required'],
  [404, 'not_found'],
  [422, 'invalid_date'],
])('drops an entry that the backend refuses with %i %s', async (status, code) => {
  post.mockRejectedValueOnce(new ApiProblem(status, code))
  box.put({ id: 'a' }, 'me')
  await box.send('me')
  expect(waiting()).toEqual([])
})

it('waits through a session that ended by itself, until the same person is back', async () => {
  box.put({ id: 'a' }, 'me')
  await box.send(null)
  await box.send(undefined)
  expect(post).not.toHaveBeenCalled()
  await box.send('me')
  expect(post).toHaveBeenCalledExactlyOnceWith({ id: 'a' })
})

it('never sends an entry as somebody else', async () => {
  box.put({ id: 'a' }, 'me')
  await box.send('someone else')
  expect(post).not.toHaveBeenCalled()
  expect(waiting()).toEqual([])
})

it('leaves nothing behind after signing out', () => {
  box.put({ id: 'a' }, 'me')
  forgetWaiting()
  expect(localStorage).toHaveLength(0)
})

it('sends nothing more once its owner has signed out, even if it had already begun', async () => {
  box.put({ id: 'a' }, 'me')
  box.put({ id: 'b' }, 'me')
  post.mockImplementationOnce(async () => forgetWaiting())
  await box.send('me')
  expect(post).toHaveBeenCalledExactlyOnceWith({ id: 'a' })
})
