import { describe, expect, it } from 'vitest'
import { consentTexts } from './consentTexts.ts'
import { helpHref, parseConsentTexts, parseHelpContent } from './content.ts'
import { helpContent } from './help.ts'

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
  it('has one text for each consent, with its version', () => {
    expect(consentTexts.map((one) => one.type)).toEqual(['service', 'health_data', 'reminders'])
    expect(consentTexts.every((one) => one.version !== '')).toBe(true)
  })
  it('refuses a consent without a version', () => {
    expect(() => parseConsentTexts({ consents: [{ type: 'service', required: true, title: 'T', text: 'T' }] })).toThrow('version')
  })
})
