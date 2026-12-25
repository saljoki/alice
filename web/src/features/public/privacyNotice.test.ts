import { readFileSync } from 'node:fs'
import { expect, test } from 'vitest'
import { parse } from 'yaml'
import { kept } from './PrivacyNoticePage.tsx'

const config = (name: string) => parse(readFileSync(`../config/${name}`, 'utf8'))
type Table = { name: string; keep: string; basis: string }
const tables = (config('retention.yaml') as { tables: Table[] }).tables
const { offered } = config('release.yaml') as { offered: { calmProgramme: boolean; addOns: boolean } }

/** Where the privacy notice speaks about each table, by the first words of the entry. */
const entries: Record<string, string> = {
  account: 'Your year of birth',
  profile_change: 'Your year of birth',
  account_deletion: 'What you agreed to',
  consent_entry: 'What you agreed to',
  account_identity: 'Your email address',
  one_time_code: 'Your email address',
  pending_signup: 'Your email address',
  user_session: 'When you signed in',
  inactivity_notice: 'When you signed in',
  rate_limit: 'How often a sign-in code',
  checkin: 'Your daily check-ins',
  checkin_week: 'Your daily check-ins',
  safety_event: 'When and why Alice showed',
  analytics_event: 'Which parts of Alice',
  analytics_day: 'Which parts of Alice',
  assessment_progress: 'Your answers',
  questionnaire_draft: 'Your answers',
  questionnaire_response: 'Your answers',
  questionnaire_score: 'Your answers',
  allocation: 'Your plans',
  allocation_choice: 'Your plans',
  flexible_plan: 'Your plans',
  plan_week: 'Your plans',
  plan_slot: 'Your plans',
  activity_session: 'Your plans',
  sos_use: 'When you used an SOS',
}
/** Empty while the programmes are switched off. Before that changes, the notice needs them, and height and weight (D-71). */
const ofProgrammes = ['programme_enrolment', 'programme_completion', 'add_on_decline']

test('the privacy notice names everything that Alice stores about someone. If not, add it there and here', () => {
  expect(offered).toMatchObject({ calmProgramme: false, addOns: false })
  const stored = tables.map(({ name }) => name).filter((name) => name !== 'flyway_schema_history' && !ofProgrammes.includes(name))
  expect(Object.keys(entries).toSorted()).toEqual(stored.toSorted())
  for (const start of Object.values(entries)) expect(kept.filter(({ what }) => what.startsWith(start)), start).toHaveLength(1)
})

test('the privacy notice says when an unused account is deleted', () => {
  expect(config('retention.yaml')).toMatchObject({ limits: { inactiveAfter: 'P24M' } })
  expect(kept.find(({ what }) => what.startsWith('When you signed in'))!.why).toContain('2 years')
})

test('the privacy notice gives the period in config/retention.yaml', () => {
  const words: Record<string, string> = { P12M: '12 months', P90D: '90 days', P1D: 'days' }
  for (const { name, keep } of tables.filter((table) => table.name in entries && table.basis !== 'none')) {
    const { long } = kept.find(({ what }) => what.startsWith(entries[name]!))!
    if (keep.startsWith('P')) expect(long, name).toContain(words[keep] ?? `the words for ${keep}`)
  }
})
