import { expect, type Page } from '@playwright/test'
import consents from '../src/generated/consents.json' with { type: 'json' }
import { newEmail } from './support.ts'

type Item = { id: string }
type Asked = { id: string; items: Item[] }

/** Calls the API as the page would, to set up quickly what isn't the subject of a test. */
export async function api<T = Record<string, unknown>>(page: Page, method: 'GET' | 'POST' | 'PUT', path: string, data?: unknown): Promise<T> {
  const token = (await page.context().cookies()).find((cookie) => cookie.name === 'XSRF-TOKEN')?.value ?? ''
  const response = await page.request.fetch(path, { method, data, headers: { 'X-XSRF-TOKEN': token } })
  expect(response.ok(), `${method} ${path}: ${response.status()} ${await response.text()}`).toBe(true)
  const text = await response.text()
  return (text === '' ? {} : JSON.parse(text)) as T
}

/** Moves the backend and the browser forward together. Open or reload a screen afterwards. */
export async function travel(page: Page, forward: { days?: number; hours?: number } = {}): Promise<Date> {
  const answer = await page.request.get(`/local/time?forwardDays=${forward.days ?? 0}&forwardHours=${forward.hours ?? 0}`)
  const now = new Date((await answer.json()) as string)
  await page.clock.setSystemTime(now)
  return now
}

/** To an hour of the day in UTC, today or tomorrow, so that a test never starts just before midnight. */
export async function travelToHour(page: Page, hour: number): Promise<Date> {
  const now = await travel(page)
  return travel(page, { hours: (hour - now.getUTCHours() + 24) % 24 })
}

export type Choose = (questionnaire: string, item: string) => number | undefined

/** Answers every questionnaire that is due. The default is a calm person who isn't very active: 1 for everything. */
export async function answerAll(page: Page, choose: Choose = () => undefined): Promise<void> {
  for (;;) {
    const { next } = await api<{ next: string | null }>(page, 'GET', '/api/assessments/due')
    if (next === null) return
    await answerOne(page, next, choose)
  }
}

export async function answerOne(page: Page, id: string, choose: Choose = () => undefined): Promise<{ safety: { trigger: string; display: string } | null; next: string | null; finished: boolean }> {
  const { items } = await api<Asked>(page, 'GET', `/api/assessments/questionnaires/${id}`)
  const answers = Object.fromEntries(items.map((item) => [item.id, choose(id, item.id) ?? (id === 'safety_question' ? 0 : 1)]))
  return api(page, 'POST', `/api/assessments/questionnaires/${id}/complete`, { answers })
}

/** A PSS-10 with this total: 4, 5, 7 and 8 count the other way round. */
export const perceivedStress = (total: number): Choose => (questionnaire, item) => {
  if (questionnaire !== 'pss10') return undefined
  const number = Number(item.slice(1))
  const points = Math.min(4, Math.max(0, total - 4 * (number - 1)))
  return [4, 5, 7, 8].includes(number) ? 4 - points : points
}

/** The first of several that has an answer decides. */
export const either = (...all: Choose[]): Choose => (questionnaire, item) => all.map((one) => one(questionnaire, item)).find((value) => value !== undefined)

type State = { offer: { id: string; reason: string; focusAreas: string[] } | null; current: { plan: string; focusAreas: string[]; since: string } | null }
export const allocation = (page: Page): Promise<State> => api<State>(page, 'GET', '/api/allocation')

/** Someone new in the time zone of the browser, for four days a week and 30 minutes, before the first question. */
export async function joinQuickly(page: Page): Promise<string> {
  const email = newEmail()
  await page.request.get('/api/auth/session')
  const { signupToken } = await verify(page, email)
  await api(page, 'POST', '/api/account', {
    signupToken,
    birthYear: 1990,
    timeZone: await page.evaluate(() => new Intl.DateTimeFormat().resolvedOptions().timeZone),
    consents: consents.map(({ type, version, required }) => ({ type, given: required, wordingVersion: version })),
  })
  // The last one only counts when the Calm Programme is on.
  await api(page, 'PUT', '/api/profile', { daysPerWeek: 4, minutesPerDay: 30, willingToFollowPlan: false })
  return email
}

export async function joinWithPlan(page: Page, choose?: Choose): Promise<string> {
  const email = await joinQuickly(page)
  await answerAll(page, choose)
  const { offer } = await allocation(page)
  await api(page, 'POST', `/api/allocation/offers/${offer?.id}/accept`, {})
  return email
}

export async function checkIn(page: Page, stress: number, mood = 5): Promise<{ safety: { trigger: string; display: string } | null }> {
  const now = await travel(page)
  const { today } = await api<{ today: string }>(page, 'GET', '/api/me')
  return api(page, 'PUT', `/api/checkins/${today}`, { stress, mood, recordedAt: now.toISOString() })
}

/** Every safety event of this user, oldest first, as in their own data export. That needs a fresh sign-in. */
export async function safetyEvents(page: Page, email: string): Promise<SafetyEvent[]> {
  await signIn(page, email)
  const { sections } = await api<{ sections: { name: string; data: unknown }[] }>(page, 'GET', '/api/privacy/export')
  return sections.find((section) => section.name === 'safety_events')?.data as SafetyEvent[]
}

export type SafetyEvent = { trigger: string; occurredAt: string; openedFrom: string | null; basedOn: Record<string, number[]> | null }

export async function signIn(page: Page, email: string): Promise<void> {
  await verify(page, email)
}

async function verify(page: Page, email: string): Promise<{ signupToken?: string }> {
  // Newest first
  const mails = async () => (await (await page.request.get(`/local/emails?to=${email}`)).json()) as { text: string }[]
  const before = (await mails()).length
  await api(page, 'POST', '/api/auth/code', { email })
  await expect.poll(async () => (await mails()).length).toBeGreaterThan(before)
  return api(page, 'POST', '/api/auth/verify', { email, code: /\b\d{6}\b/.exec((await mails())[0]?.text ?? '')?.[0] })
}
