import { expect, it, vi } from 'vitest'
import type { Answers } from '../api/types.ts'
import { AnswerSaver, type SaveState } from './answerSaver.ts'

const later = () => {
  const calls: { answers: Answers; done: () => void; fail: () => void }[] = []
  const send = (answers: Answers) =>
    new Promise<void>((resolve, reject) => calls.push({ answers, done: resolve, fail: () => reject(new Error('offline')) }))
  return { calls, send }
}

it('saves the first answer at once and collects the ones given meanwhile', async () => {
  const { calls, send } = later()
  const saver = new AnswerSaver(send, () => {})
  saver.add('q1', 1)
  saver.add('q2', 2)
  saver.add('q2', 3)
  expect(calls.map((call) => call.answers)).toEqual([{ q1: 1 }])
  calls[0]?.done()
  await vi.waitFor(() => expect(calls).toHaveLength(2))
  expect(calls[1]?.answers).toEqual({ q2: 3 })
})

it('sends what failed together with the next answer, and never an older value', async () => {
  const { calls, send } = later()
  const states: SaveState[] = []
  const saver = new AnswerSaver(send, (state) => states.push(state))
  saver.add('q1', 1)
  saver.add('q1', 4)
  calls[0]?.fail()
  await vi.waitFor(() => expect(states).toEqual(['failed']))
  saver.add('q2', 2)
  expect(calls[1]?.answers).toEqual({ q1: 4, q2: 2 })
  calls[1]?.done()
  await vi.waitFor(() => expect(states).toEqual(['failed', 'saved']))
})

it('waits for the call on its way before completing and starts no other', async () => {
  const { calls, send } = later()
  const saver = new AnswerSaver(send, () => {})
  saver.add('q1', 1)
  saver.add('q2', 2)
  let stopped = false
  const stopping = saver.stop().then(() => (stopped = true))
  await Promise.resolve()
  expect(stopped).toBe(false)
  calls[0]?.done()
  await stopping
  expect(calls).toHaveLength(1)
})
