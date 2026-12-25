import { beforeEach, expect, it, vi } from 'vitest'
import { alice } from '../api/alice.ts'
import { ApiProblem } from '../api/client.ts'
import { logHelpOpened, sendWaitingHelpLog } from './helpLog.ts'

const sent = vi.spyOn(alice, 'helpOpened')
const waiting = () => JSON.parse(localStorage.getItem('alice.help-opened') ?? '[]') as { id: string; screen: string }[]

beforeEach(() => {
  localStorage.clear()
  sent.mockReset().mockResolvedValue(undefined)
})

it('logs at once when signed in', async () => {
  logHelpOpened('home', true)
  await vi.waitFor(() => expect(waiting()).toEqual([]))
  expect(sent).toHaveBeenCalledExactlyOnceWith(expect.objectContaining({ screen: 'home' }))
})
it('keeps it for later while offline, with the same ID', async () => {
  sent.mockRejectedValueOnce(new ApiProblem(0, 'offline'))
  logHelpOpened('plan', true)
  await vi.waitFor(() => expect(sent).toHaveBeenCalledTimes(1))
  const [entry] = waiting()
  await sendWaitingHelpLog(true)
  expect(sent).toHaveBeenLastCalledWith(entry)
  expect(waiting()).toEqual([])
})
it('waits while nobody knows who is signed in, and forgets it when it is nobody', async () => {
  logHelpOpened('home', undefined)
  expect(waiting()).toHaveLength(1)
  await sendWaitingHelpLog(false)
  expect(waiting()).toEqual([])
  expect(sent).not.toHaveBeenCalled()
})
it('drops what the backend refuses', async () => {
  sent.mockRejectedValueOnce(new ApiProblem(400, 'invalid_request'))
  logHelpOpened('home', true)
  await vi.waitFor(() => expect(waiting()).toEqual([]))
})
it('never throws, even without storage', () => {
  const blocked = vi.spyOn(Storage.prototype, 'setItem').mockImplementation(() => {
    throw new Error('blocked')
  })
  expect(() => logHelpOpened('home', true)).not.toThrow()
  blocked.mockRestore()
})
