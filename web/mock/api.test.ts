// @vitest-environment node
import { readFileSync } from 'node:fs'
import { expect, it } from 'vitest'
import { parse } from 'yaml'
import type { ActiveWeek, AllocationState, AssessmentsDue, Me } from '../src/api/types.ts'
import { standingOf } from '../src/domain/standing.ts'
import { answer, setHelpContent } from './api.ts'
import { itemsOf } from './data.ts'
import { presets, type Preset, type State, stateFor, today } from './state.ts'

const call = (state: State, method: string, path: string, body?: unknown) => answer(state, method, path, new URLSearchParams(), body)
const read = <T>(state: State, path: string) => call(state, 'GET', path).body as T
const standing = (state: State) =>
  standingOf({
    session: { signedIn: state.signedIn },
    me: read<Me>(state, '/me'),
    due: read<AssessmentsDue>(state, '/assessments/due'),
    allocation: read<AllocationState>(state, '/allocation'),
  })

it('leads from the first visit to a week of activities', () => {
  const state = stateFor('signed-out')
  expect(call(state, 'GET', '/me').status).toBe(401)
  expect(call(state, 'POST', '/auth/verify', { email: 'new@example.com', code: '000000' }).status).toBe(422)
  const { signupToken } = call(state, 'POST', '/auth/verify', { email: 'new@example.com', code: '123456' }).body as { signupToken: string }
  const consents = ['service', 'health_data', 'reminders'].map((type) => ({ type, given: type !== 'reminders', wordingVersion: '1' }))
  const account = { signupToken, birthYear: 1990, turned18: false, timeZone: 'Europe/London', consents }
  expect(call(state, 'POST', '/account', { ...account, birthYear: Number(today().slice(0, 4)) - 17 }).body).toMatchObject({ code: 'under_18' })
  expect(call(state, 'POST', '/account', account).status).toBe(201)
  expect(standing(state)).toBe('profile_incomplete')

  call(state, 'PUT', '/profile', { daysPerWeek: 3, minutesPerDay: 30 })
  expect(standing(state)).toBe('questionnaires_due')
  for (let next = read<AssessmentsDue>(state, '/assessments/due').next; next !== null; ) {
    const path = `/assessments/questionnaires/${next}/complete`
    expect(call(state, 'POST', path, { answers: {} }).body).toMatchObject({ code: 'unanswered' })
    const answers = Object.fromEntries(itemsOf(next).map((item) => [item.id, 1]))
    const done = call(state, 'POST', path, { answers }).body as { next: string | null; safety: unknown }
    expect(done.safety).toEqual(next === 'safety_question' ? { trigger: 's1', display: 'screen' } : null)
    next = done.next
  }
  expect(standing(state)).toBe('offer_waiting')

  call(state, 'POST', `/allocation/offers/${state.allocation.offer?.id}/accept`, {})
  expect(standing(state)).toBe('home')
  const slot = read<ActiveWeek>(state, '/plan/week').slots[0]
  const completion = { completionId: 'c1', durationSeconds: 600, stoppedEarly: false }
  call(state, 'POST', `/plan/slots/${slot?.id}/complete`, completion)
  expect(call(state, 'POST', `/plan/slots/${slot?.id}/complete`, completion).body).toMatchObject({ done: 1, total: 3 })
  expect(state.history).toHaveLength(1)
})

it('counts what was done, whatever the slot has by now', () => {
  const state = stateFor('home')
  const slot = read<ActiveWeek>(state, '/plan/week').slots[1]
  call(state, 'POST', `/plan/slots/${slot?.id}/swap`, { activityId: 'CAL-05' })
  const completion = { completionId: 'c1', durationSeconds: 600, stoppedEarly: false, activityId: 'CAL-02' }
  const week = call(state, 'POST', `/plan/slots/${slot?.id}/complete`, completion).body as ActiveWeek
  expect(week.slots[1]).toMatchObject({ status: 'done', activity: { id: 'CAL-02' } })
})

it('locks everything else once health consent is withdrawn', () => {
  const state = stateFor('home')
  call(state, 'POST', '/consents', { type: 'health_data', given: false, wordingVersion: '1' })
  expect(read<Me>(state, '/me')).toMatchObject({ access: 'locked', lockedBecause: 'health_data' })
  expect(call(state, 'GET', '/plan/week')).toMatchObject({ status: 403, body: { code: 'consent_required' } })
  call(state, 'POST', '/consents', { type: 'health_data', given: true, wordingVersion: '1' })
  expect(call(state, 'GET', '/plan/week').status).toBe(200)
})

it('brings up help after sustained stress, as a whole screen only the first time', () => {
  const state = stateFor('distress')
  const save = () => call(state, 'PUT', `/checkins/${today()}`, { stress: 9, mood: 2 }).body
  expect(save()).toMatchObject({ safety: { trigger: 's2', display: 'screen' } })
  expect(save()).toMatchObject({ safety: { trigger: 's2', display: 'card' } })
})

it('answers every read in every state without failing', () => {
  setHelpContent(parse(readFileSync('../config/safety.yaml', 'utf8')))
  const reads = ['/auth/session', '/identity', '/consents', '/me', '/assessments/due', '/assessments/questionnaires/pss10', '/checkins', '/safety/resources', '/safety/card', '/allocation', '/copy', '/plan/week', '/history', '/sos', '/programmes']
  for (const preset of Object.keys(presets) as Preset[]) {
    const state = stateFor(preset)
    for (const path of reads) expect([200, 401, 403], `${preset} ${path}`).toContain(call(state, 'GET', path).status)
  }
})
