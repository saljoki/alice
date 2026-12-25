import { beforeEach, expect, it, vi } from 'vitest'
import { alice } from '../api/alice.ts'
import { ApiProblem } from '../api/client.ts'
import type { SlotCompletion } from '../api/types.ts'
import { forgetFinished, noteFinished, sendWaitingActivities } from './finishedLog.ts'

const sent = vi.spyOn(alice, 'completeSlot')
const completion: SlotCompletion = { completionId: 'a', activityId: 'CAL-05', durationSeconds: 300, stoppedEarly: false, finishedAt: '2026-01-05T10:00:00Z' }

beforeEach(() => {
  localStorage.clear()
  sent.mockReset().mockResolvedValue({ status: 'none' })
})

it('saves a finished activity later, with the time it was finished, and says when it arrived', async () => {
  sent.mockRejectedValueOnce(new ApiProblem(0, 'offline'))
  noteFinished('slot', completion, 'me')
  expect(await sendWaitingActivities('me')).toBe(false)
  expect(await sendWaitingActivities('me')).toBe(true)
  expect(await sendWaitingActivities('me')).toBe(false)
  expect(sent.mock.calls).toEqual([['slot', completion], ['slot', completion]])
})
it('doesn’t send again what the page itself has saved', async () => {
  noteFinished('slot', completion, 'me')
  forgetFinished('a')
  expect(await sendWaitingActivities('me')).toBe(false)
  expect(sent).not.toHaveBeenCalled()
})
