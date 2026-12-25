import { expect, it } from 'vitest'
import type { RhythmStep } from '../api/types.ts'
import { clockText, stepAt, stepStart } from './guide.ts'
import { hasWords, journalText } from './journal.ts'
import { breathAt, phasesOf, rhythmSeconds } from './rhythm.ts'
import { sosFallback } from './sosFallback.ts'
import { runsOf } from './trend.ts'

// The labels say something else on purpose: only the kind may decide.
const sighing: RhythmStep[] = [
  { kind: 'in', label: 'Start without holding back', seconds: 3 },
  { kind: 'in', label: 'Reach out for a little more', seconds: 1 },
  { kind: 'out', label: 'Let it all go', seconds: 6 },
]
const box = (['in', 'hold', 'out', 'hold'] as const).map((kind): RhythmStep => ({ kind, label: 'Four', seconds: 4 }))

it('fills up in two breaths and lets go in one', () => {
  expect(phasesOf(sighing).map(({ startsAt, from, to }) => [startsAt, from, to])).toEqual([[0, 0, 0.75], [3, 0.75, 1], [4, 1, 0]])
})
it('keeps the level while holding, full or empty', () => {
  expect(phasesOf(box).map(({ from, to }) => [from, to])).toEqual([[0, 1], [1, 1], [1, 0], [0, 0]])
})
it('says what to do at any moment, also on the edge between two phases and in a later round', () => {
  const phases = phasesOf(sighing)
  expect(breathAt(phases, 0)).toEqual({ index: 0, label: 'Start without holding back', secondsLeft: 3, level: 0 })
  expect(breathAt(phases, 2.9)).toMatchObject({ index: 0, secondsLeft: 1 })
  expect(breathAt(phases, 3)).toMatchObject({ index: 1, secondsLeft: 1, level: 0.75 })
  expect(breathAt(phases, 4)).toMatchObject({ index: 2, secondsLeft: 6, level: 1 })
  expect(breathAt(phases, 27)?.level).toBeCloseTo(0.5)
  expect(breathAt([], 5)).toBeNull()
})
it('ends after a whole round', () => {
  expect(rhythmSeconds(sighing, 3)).toBe(180)
  expect(rhythmSeconds(box, 3)).toBe(192)
  expect(rhythmSeconds([], 3)).toBe(0)
})
it('has every SOS exercise on board, each within the 1 to 5 minutes of the specification', () => {
  expect(sosFallback.exercises.map((one) => one.id)).toContain(sosFallback.suggested)
  for (const { rhythm, minutes } of sosFallback.exercises) {
    expect(rhythmSeconds(rhythm, minutes)).toBeGreaterThanOrEqual(60)
    expect(rhythmSeconds(rhythm, minutes)).toBeLessThanOrEqual(300)
  }
})

it('shares the time between the steps', () => {
  expect([0, 199, 200, 599, 600, 900].map((seconds) => stepAt(seconds, 600, 3))).toEqual([0, 0, 1, 2, 2, 2])
  for (let step = 0; step < 7; step++) expect(stepAt(stepStart(step, 600, 7), 600, 7)).toBe(step)
})
it('writes times the way a clock does', () => {
  expect([0, 9, 75, 600, -3].map(clockText)).toEqual(['0:00', '0:09', '1:15', '10:00', '0:00'])
})

it('breaks the line where a day was missed', () => {
  expect(runsOf([null, 4, 5, null, 0, null])).toEqual([[{ index: 1, value: 4 }, { index: 2, value: 5 }], [{ index: 4, value: 0 }]])
  expect(runsOf([null, null])).toEqual([])
})

it('leaves empty answers out of a copy', () => {
  const entries = [{ prompt: 'First?', text: ' A walk. ' }, { prompt: 'Second?', text: '  ' }]
  expect(journalText('Gratitude journal', '2026-03-29', entries)).toBe('Gratitude journal, Sunday 29 March\n\nFirst?\nA walk.')
  expect([hasWords(entries), hasWords(entries.slice(1))]).toEqual([true, false])
})
