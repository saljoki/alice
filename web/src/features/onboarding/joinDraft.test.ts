import { expect, it } from 'vitest'
import { consentTexts } from '../../domain/consentTexts.ts'
import { keepDraft, reachableStep, readDraft } from './joinDraft.ts'

const consents = [{ type: 'service', given: true, wordingVersion: '1' }] as const
const agreed = { consents: [...consents] }
const adult = { ...agreed, birthYear: 1990, turned18: false }

it('never skips a step that is still open', () => {
  expect(reachableStep(null, {})).toBe('consent')
  expect(reachableStep('no-such-step', adult)).toBe('consent')
  expect(reachableStep('birth-year', {})).toBe('consent')
  expect(reachableStep('email', agreed)).toBe('birth-year')
  expect(reachableStep('email', { ...agreed, birthYear: 2008 })).toBe('birth-year')
  expect(reachableStep('turned-18', { ...agreed, birthYear: 2008 })).toBe('turned-18')
  expect(reachableStep('email', adult)).toBe('email')
  expect(reachableStep('code', adult)).toBe('email')
  expect(reachableStep('code', { ...adult, email: 'a@example.com' })).toBe('code')
  expect(reachableStep('too-young', {})).toBe('too-young')
})

it('asks for consent again when the wording has changed since (D-32)', () => {
  const current = consentTexts.map(({ type, version }) => ({ type, given: true, wordingVersion: version }))
  keepDraft({ ...adult, consents: current })
  expect(readDraft()).toEqual({ ...adult, consents: current })
  keepDraft({ ...adult, consents: current.map((one) => ({ ...one, wordingVersion: 'older' })) })
  expect(readDraft()).toEqual({ birthYear: 1990, turned18: false })
})
