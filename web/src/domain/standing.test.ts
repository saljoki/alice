import { describe, expect, it } from 'vitest'
import type { AllocationState, AssessmentsDue, Me, Offer } from '../api/types.ts'
import { entryScreenOf, type Facts, redirectFor, standingOf, startOf } from './standing.ts'

const me: Me = {
  access: 'active',
  lockedBecause: null,
  deletionOn: null,
  accountId: 'one',
  profile: { sex: null, daysPerWeek: 3, minutesPerDay: 30, willingToFollowPlan: null, hasBmi: false },
  asks: { willingToFollowPlan: false, bodyMeasurements: false },
  timeZone: 'Europe/London',
  today: '2026-01-05',
}
const due = (occasion: AssessmentsDue['occasion'], next: string | null): AssessmentsDue => ({
  occasion, next, questionnaires: [], itemsTotal: 0, itemsAnswered: 0,
})
const offer = (reason: Offer['reason']): AllocationState => ({ offer: { reason } as Offer, current: null })
const facts = (changes: Partial<Facts> = {}): Facts => ({
  session: { signedIn: true },
  me,
  due: due(null, null),
  allocation: { offer: null, current: null },
  ...changes,
})

describe('standingOf', () => {
  it.each<[string, Facts, string]>([
    ['no session', facts({ session: { signedIn: false }, me: null }), 'signed_out'],
    ['a lock comes before everything else', facts({ me: { ...me, access: 'locked' }, due: null, allocation: null }), 'locked'],
    ['no time given', facts({ me: { ...me, profile: { ...me.profile, daysPerWeek: null } } }), 'profile_incomplete'],
    ['willingness is asked but not answered', facts({ me: { ...me, asks: { ...me.asks, willingToFollowPlan: true } } }), 'profile_incomplete'],
    ['skipping sex and measurements is fine', facts(), 'home'],
    ['onboarding questionnaires', facts({ due: due('onboarding', 'pss10') }), 'questionnaires_due'],
    ['questionnaires come before the plan', facts({ due: due('onboarding', 'pss10'), allocation: offer('first') }), 'questionnaires_due'],
    ['later questionnaires wait on Home', facts({ due: due('week_4', 'pss10') }), 'home'],
    ['the first plan', facts({ allocation: offer('first') }), 'offer_waiting'],
    ['a later change waits on Home', facts({ allocation: offer('reassessment') }), 'home'],
  ])('%s', (_, given, expected) => expect(standingOf(given)).toBe(expected))
})

describe('redirectFor', () => {
  it('never sends anyone in a circle', () => {
    for (const standing of Object.keys(startOf) as (keyof typeof startOf)[]) {
      expect(redirectFor(standing, startOf[standing])).toBeNull()
    }
  })
  it('keeps help and SOS open to everyone', () => {
    for (const standing of Object.keys(startOf) as (keyof typeof startOf)[]) {
      expect(redirectFor(standing, '/help')).toBeNull()
      expect(redirectFor(standing, '/sos')).toBeNull()
    }
  })
  it('sends people to their own start', () => {
    expect(redirectFor('signed_out', '/plan')).toBe('/welcome')
    expect(redirectFor('home', '/sign-in')).toBe('/')
    expect(redirectFor('locked', '/settings/privacy')).toBe('/locked')
    expect(redirectFor('offer_waiting', '/')).toBe('/your-plan')
  })
  it('lets people change consent during onboarding', () => {
    expect(redirectFor('questionnaires_due', '/settings/privacy')).toBeNull()
  })
})

it('names the screen a control was pressed on', () => {
  expect(entryScreenOf('/')).toBe('home')
  expect(entryScreenOf('/plan')).toBe('plan')
  expect(entryScreenOf('/plan/0b0d/session')).toBe('session')
  expect(entryScreenOf('/programme/sessions/W1-S1')).toBe('session')
  expect(entryScreenOf('/questionnaires/pss10')).toBe('onboarding')
  expect(entryScreenOf('/settings/privacy')).toBe('settings')
})
