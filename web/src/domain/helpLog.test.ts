import { beforeEach, expect, it, vi } from 'vitest'
import { alice } from '../api/alice.ts'
import { ApiProblem } from '../api/client.ts'
import { logHelpOpened, sendWaitingHelpLog } from './helpLog.ts'

const sent = vi.spyOn(alice, 'helpOpened')
const waiting = () => (JSON.parse(localStorage.getItem('alice.help-opened') ?? '[]') as { entry: { id: string; screen: string } }[]).map(({ entry }) => entry)

beforeEach(() => {
  localStorage.clear()
  sent.mockReset().mockResolvedValue(undefined)
})

it('logs at once when signed in', async () => {
  logHelpOpened('home', 'me')
  await vi.waitFor(() => expect(waiting()).toEqual([]))
  expect(sent).toHaveBeenCalledExactlyOnceWith(expect.objectContaining({ screen: 'home' }))
})
it('keeps it for later while offline, with the same ID', async () => {
  sent.mockRejectedValueOnce(new ApiProblem(0, 'offline'))
  logHelpOpened('plan', 'me')
  await vi.waitFor(() => expect(sent).toHaveBeenCalledTimes(1))
  const [entry] = waiting()
  await sendWaitingHelpLog('me')
  expect(sent).toHaveBeenLastCalledWith(entry)
  expect(waiting()).toEqual([])
})
it('waits while nobody knows who is signed in, and forgets it when it is nobody', async () => {
  logHelpOpened('home', undefined)
  expect(waiting()).toHaveLength(1)
  await sendWaitingHelpLog(null)
  expect(waiting()).toEqual([])
  logHelpOpened('home', null)
  expect(waiting()).toEqual([])
  expect(sent).not.toHaveBeenCalled()
})
it('never throws, even without storage', () => {
  const blocked = vi.spyOn(Storage.prototype, 'setItem').mockImplementation(() => {
    throw new Error('blocked')
  })
  expect(() => logHelpOpened('home', 'me')).not.toThrow()
  blocked.mockRestore()
})
