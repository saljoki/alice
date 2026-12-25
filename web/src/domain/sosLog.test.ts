import { beforeEach, expect, it, vi } from 'vitest'
import { alice } from '../api/alice.ts'
import { ApiProblem } from '../api/client.ts'
import type { SosUse } from '../api/types.ts'
import { noteSosUse, sendWaitingSosLog } from './sosLog.ts'

const sent = vi.spyOn(alice, 'sosUsed')
const use: SosUse = { id: 'a', exerciseId: 'SOS-02', durationSeconds: 60, before: 7, after: null, usedAt: '2026-01-05T10:00:00Z', entryScreen: 'home' }

beforeEach(() => {
  localStorage.clear()
  sent.mockReset().mockResolvedValue(undefined)
})

it('sends one use once, with the rating that came later', async () => {
  noteSosUse(use, true)
  noteSosUse({ ...use, after: 4 }, true)
  await sendWaitingSosLog(true)
  await sendWaitingSosLog(true)
  expect(sent).toHaveBeenCalledExactlyOnceWith({ ...use, after: 4 })
})
it('waits while offline', async () => {
  sent.mockRejectedValueOnce(new ApiProblem(0, 'offline'))
  noteSosUse(use, undefined)
  await sendWaitingSosLog(undefined)
  expect(sent).not.toHaveBeenCalled()
  await sendWaitingSosLog(true)
  await sendWaitingSosLog(true)
  expect(sent).toHaveBeenCalledTimes(2)
})
it('keeps nothing for someone who is signed out', async () => {
  noteSosUse(use, false)
  expect(localStorage).toHaveLength(0)
})
