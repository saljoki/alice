import { describe, expect, it } from 'vitest'
import type { ProgrammeProgress } from '../api/types.ts'
import { nextSession, placeOf, sessionsText, weekStateText } from './programme.ts'

type State = 'done' | 'open' | 'locked'
const week = (number: number, state: State, sessions: State[], opensOn: string | null = null): ProgrammeProgress['weeks'][number] => ({
  number,
  theme: `Theme ${number}`,
  state,
  opensOn,
  sessions: sessions.map((one, index) => ({ id: `W${number}-S${index + 1}`, title: `Session ${index + 1}`, core: index < 3, minutes: 10, state: one })),
})
const programme = (weeks: ProgrammeProgress['weeks'], currentWeek: number, status: ProgrammeProgress['status'] = 'active'): ProgrammeProgress => ({
  programmeId: 'calm', title: 'Calm Programme', status, pace: 'standard', sessionsPerWeek: 5, currentWeek, weeks,
})
const today = '2026-12-24'

describe('the next session', () => {
  it('comes from the current week first, then from an earlier one', () => {
    const early = week(1, 'done', ['done', 'done', 'done', 'open'])
    expect(nextSession(programme([early, week(2, 'open', ['done', 'open', 'locked'])], 2))?.id).toBe('W2-S2')
    expect(nextSession(programme([early, week(2, 'done', ['done', 'done', 'done'])], 2))?.id).toBe('W1-S4')
  })
  it('is missing while nothing is open', () => {
    expect(nextSession(programme([week(1, 'locked', ['done', 'locked'])], 1, 'paused'))).toBeUndefined()
  })
})

const text = (one: ProgrammeProgress['weeks'][number], status: ProgrammeProgress['status'] = 'active') => weekStateText(one, programme([one], 1, status), today)

describe('the words for a week', () => {
  it.each([
    [week(1, 'done', ['done', 'done', 'done']), 'Done'],
    [week(1, 'done', ['done', 'done', 'done', 'locked']), 'Done, 3 of 4 sessions done'],
    [week(1, 'open', ['open', 'locked', 'locked']), '0 of 3 sessions done'],
    [week(3, 'locked', ['locked'], '2026-12-25'), 'Opens on Friday 25 December'],
    [week(3, 'locked', ['locked']), 'Opens after week 2'],
  ])('fit its state', (one, words) => expect(text(one)).toBe(words))
  it('don’t promise a day while the programme is paused', () => {
    expect(text(week(3, 'locked', ['locked']), 'paused')).toBe('Here when you come back')
    expect(text(week(2, 'locked', ['done', 'locked']), 'paused')).toBe('1 of 2 sessions done')
  })
})

const countsAt = (sessionsPerWeek: number, one: ProgrammeProgress['weeks'][number]) => {
  const mine = { ...programme([one], 1), sessionsPerWeek }
  return [sessionsText(one, mine), weekStateText(one, mine, today)]
}

it('counts against the sessions the user chose for a week, and never says that they did too many', () => {
  expect(countsAt(3, week(1, 'open', ['open', 'locked', 'locked', 'locked', 'locked']))).toEqual(['0 of 3 sessions done', '0 of 3 sessions done'])
  expect(countsAt(3, week(1, 'done', ['done', 'done', 'done', 'open', 'open']))).toEqual(['3 of 3 sessions done', 'Done'])
  expect(countsAt(3, week(1, 'done', ['done', 'done', 'done', 'done', 'open']))).toEqual(['4 of 4 sessions done', 'Done'])
  expect(countsAt(4, week(1, 'done', ['done', 'done', 'done', 'open', 'open']))).toEqual(['3 of 4 sessions done', 'Done, 3 of 4 sessions done'])
})

it('finds where a session belongs', () => {
  const calm = programme([week(1, 'done', ['done', 'done']), week(2, 'open', ['open'])], 2)
  expect(placeOf({ calm, addOn: null, addOnOffer: null }, 'W2-S1')?.week.number).toBe(2)
  expect(placeOf({ calm, addOn: null, addOnOffer: null }, 'elsewhere')).toBeNull()
  expect(placeOf(undefined, 'W2-S1')).toBeNull()
})
