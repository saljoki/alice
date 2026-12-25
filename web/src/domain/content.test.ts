import { describe, expect, it } from 'vitest'
import { consentTexts } from './consentTexts.ts'
import { helpHref, parseConsentTexts, parseHelpContent, parseNeutralTexts, parseSos } from './content.ts'
import { helpContent } from './help.ts'
import { sosFallback } from './sosFallback.ts'

const resource = { id: 'a', name: 'A', description: 'About A', hours: 'Always', action: { type: 'call', value: '123', label: 'Call 123' } }

describe('help content', () => {
  it('holds the services of D-40', () => {
    expect(helpContent.resources.map((one) => one.id)).toEqual(['emergency', 'samaritans', 'shout', 'nhs111', 'lifeline'])
    expect(helpContent.message).not.toContain('\n')
  })
  it.each([
    ['no resources', { message: 'Hello', resources: [] }],
    ['no message', { resources: [resource] }],
    ['a missing label', { message: 'Hello', resources: [{ ...resource, action: { type: 'call', value: '123' } }] }],
    ['a number with spaces', { message: 'Hello', resources: [{ ...resource, action: { type: 'call', value: '116 123', label: 'Call' } }] }],
    ['an unsafe link', { message: 'Hello', resources: [{ ...resource, action: { type: 'web', value: 'http://example.org', label: 'Open' } }] }],
  ])('fails the build for %s', (_, yaml) => expect(() => parseHelpContent(yaml)).toThrow())
  it('links to a call, a text and a page', () => {
    expect(helpHref({ type: 'call', value: '116123', label: '' })).toBe('tel:116123')
    expect(helpHref({ type: 'text', value: '85258', label: '', prefill: 'SHOUT' })).toBe('sms:85258?&body=SHOUT')
    expect(helpHref({ type: 'web', value: 'https://example.org', label: '' })).toBe('https://example.org')
  })
})

describe('consent texts', () => {
  it('has a text with its version for what the web asks. Only an app that sends reminders asks about them', () => {
    expect(consentTexts.map((one) => one.type)).toEqual(['service', 'health_data'])
    expect(consentTexts.every((one) => one.version !== '')).toBe(true)
  })
  it('refuses a consent without a version', () => {
    expect(() => parseConsentTexts({ consents: [{ type: 'service', required: true, title: 'T', text: 'T' }] })).toThrow('version')
  })
})

const step = { kind: 'in', label: 'Breathe in', seconds: 3 }
const lending = (...rhythm: unknown[]) => ({ activities: [{ id: 'CAL-05', rhythm }] })

describe('SOS exercises', () => {
  const exercise = { id: 'SOS-02', name: 'Sighing', description: 'Slowly', rhythmFrom: 'CAL-05', versions: [{ minutes: 3 }] }
  const lender = lending(step)
  const plan = { sos: { cyclic_sighing: 'SOS-02' } }

  it('has every exercise with its rhythm, and suggests cyclic sighing (D-50)', () => {
    expect(sosFallback.exercises.map((one) => one.name)).toEqual(['Box breathing', 'Cyclic sighing', 'Resonance breathing'])
    expect(sosFallback.exercises.every((one) => one.rhythm.length > 0 && one.minutes === 3)).toBe(true)
    expect(sosFallback.suggested).toBe('SOS-02')
  })
  it('takes the rhythm from the activity it is a short version of', () => {
    expect(parseSos({ activities: [exercise] }, lender, plan).exercises[0]?.rhythm).toEqual([step])
  })
  it.each([
    ['an exercise without a rhythm', { ...exercise, rhythmFrom: 'CAL-99' }, plan],
    ['an exercise without a length', { ...exercise, versions: [{}] }, plan],
    ['a suggestion that does not exist', exercise, { sos: { cyclic_sighing: 'SOS-09' } }],
  ])('fails the build for %s', (_, one, suggestion) => expect(() => parseSos({ activities: [one] }, lender, suggestion)).toThrow())
  it.each(['kind', 'label', 'seconds'])('fails the build for a part of the rhythm without its %s', (key) =>
    expect(() => parseSos({ activities: [exercise] }, lending(step, { ...step, [key]: undefined }), plan)).toThrow(key))
  it('fails the build for a part that is neither in, hold nor out', () =>
    expect(() => parseSos({ activities: [exercise] }, lending({ ...step, kind: 'pause' }), plan)).toThrow('pause'))
})

it('fails the build for a text without a neutral wording', () => {
  expect(parseNeutralTexts({ texts: [{ id: 'home.greeting', neutral: 'Hello.' }] })).toEqual({ 'home.greeting': 'Hello.' })
  expect(() => parseNeutralTexts({ texts: [{ id: 'home.greeting' }] })).toThrow('neutral')
})
