import { type APIResponse, expect, type Page } from '@playwright/test'
import { fillInNext } from '../e2e/support.ts'
import { consentTexts } from '../src/domain/consentTexts.ts'

/** Everything the page or the backend got wrong during a journey. */
export function watchForErrors(page: Page): string[] {
  const errors: string[] = []
  // WebKit reports this when someone leaves before an answer has come. All our requests stay on one address, where
  // access control has nothing to check.
  page.on('pageerror', (error) => error.message.endsWith('due to access control checks.') || errors.push(`page: ${error.message}`))
  page.on('console', (message) => {
    if (message.type() === 'error') errors.push(`console: ${message.text()} ${message.location().url}`)
  })
  page.on('response', (response) => {
    if (response.status() >= 400) errors.push(`${response.status()} ${response.request().method()} ${new URL(response.url()).pathname}`)
  })
  return errors
}

export const newEmail = () => `someone-${crypto.randomUUID().slice(0, 8)}@example.com`

type Mail = { to: string; subject: string; text: string }

/** Newest first. */
export const emailsTo = async (page: Page, email: string): Promise<Mail[]> => (await page.request.get(`/local/emails?to=${email}`)).json()

/** The newest code sent to an address. `after` is the code it had before, when another one is on its way. */
export async function codeFor(page: Page, email: string, after = ''): Promise<string> {
  let code = ''
  await expect(async () => {
    code = (await emailsTo(page, email)).map(({ text }) => text.match(/\b\d{6}\b/)?.[0]).find(Boolean) ?? ''
    expect(code).not.toBe('')
    expect(code).not.toBe(after)
  }).toPass()
  return code
}

/** The backend's time. Moves it forward first, for everyone, if asked to. */
export const backendTime = async (page: Page, forward: { days?: number; hours?: number } = {}): Promise<Date> =>
  new Date(await (await page.request.get('/local/time', { params: { forwardDays: forward.days ?? 0, forwardHours: forward.hours ?? 0 } })).json())

/** Moves the backend and this browser to the same later moment. The page keeps running, as if it had stayed open. */
export async function travel(page: Page, forward: { days?: number; hours?: number }): Promise<Date> {
  const now = await backendTime(page, forward)
  await page.clock.setSystemTime(now)
  return now
}

/** Calls the API as the user of this page, without the app. */
export async function call(page: Page, method: 'GET' | 'POST' | 'PUT', path: string, body?: unknown): Promise<APIResponse> {
  const token = async () => (await page.context().cookies()).find((cookie) => cookie.name === 'XSRF-TOKEN')?.value
  if (!(await token())) await page.request.get('/api/auth/session')
  return page.request.fetch(path, { method, headers: { 'X-XSRF-TOKEN': decodeURIComponent((await token()) ?? '') }, ...(body === undefined ? {} : { data: body }) })
}

async function answer<T>(page: Page, method: 'GET' | 'POST' | 'PUT', path: string, body?: unknown): Promise<T> {
  const response = await call(page, method, path, body)
  expect(response.ok(), `${response.status()} ${method} ${path} ${await response.text()}`).toBe(true)
  const text = await response.text()
  return (text === '' ? undefined : JSON.parse(text)) as T
}

export const read = <T>(page: Page, path: string): Promise<T> => answer<T>(page, 'GET', path)

/** Asks for a code. All tests share one address, so an hour passes when the limit for it is reached. */
async function askForCode(page: Page, email: string): Promise<string> {
  const before = (await emailsTo(page, email))[0]?.text.match(/\b\d{6}\b/)?.[0]
  if ((await call(page, 'POST', '/api/auth/code', { email })).status() === 429) {
    await backendTime(page, { hours: 1 })
    await answer(page, 'POST', '/api/auth/code', { email })
  }
  return codeFor(page, email, before)
}

type Item = { id: string }
type Scale = { type: 'choice'; options: { value: number }[] } | { type: 'slider'; min: number; max: number } | { type: 'yes_no' }

type Someone = {
  timeZone?: string
  daysPerWeek?: number
  minutesPerDay?: number
  /** Where they stop: `profile` before "about you", `questions` before the questionnaires and `offer` before the first plan. */
  until?: 'profile' | 'questions' | 'offer' | 'plan'
  focusAreas?: ('move' | 'connect' | 'calm')[]
}

/** Someone who has joined already, in about a second and without the screens. The browser then has the backend's time. */
export async function newUser(page: Page, { timeZone = 'Europe/London', daysPerWeek = 4, minutesPerDay = 30, until = 'plan', focusAreas }: Someone = {}): Promise<string> {
  const email = newEmail()
  const { signupToken } = await answer<{ signupToken: string }>(page, 'POST', '/api/auth/verify', { email, code: await askForCode(page, email) })
  await answer(page, 'POST', '/api/account', {
    signupToken,
    birthYear: 1990,
    timeZone,
    consents: consentTexts.map(({ type, version }) => ({ type, given: true, wordingVersion: version })),
  })
  await page.clock.setSystemTime(await backendTime(page))
  if (until === 'profile') return email
  await answer(page, 'PUT', '/api/profile', { daysPerWeek, minutesPerDay })
  if (until === 'questions') return email
  for (;;) {
    const { next } = await read<{ next: string | null }>(page, '/api/assessments/due')
    if (next === null) break
    const { items, scale } = await read<{ items: Item[]; scale: Scale }>(page, `/api/assessments/questionnaires/${next}`)
    const low = scale.type === 'choice' ? scale.options[1]!.value : scale.type === 'slider' ? Math.ceil((scale.min + scale.max) / 2) : 0
    await answer(page, 'POST', `/api/assessments/questionnaires/${next}/complete`, { answers: Object.fromEntries(items.map(({ id }) => [id, low])) })
  }
  if (until === 'offer') return email
  const { offer } = await read<{ offer: { id: string } }>(page, '/api/allocation')
  await answer(page, 'POST', `/api/allocation/offers/${offer.id}/accept`, focusAreas ? { focusAreas } : {})
  return email
}

/** Signs in on the sign-in screen. */
export async function signIn(page: Page, email: string): Promise<void> {
  const before = (await emailsTo(page, email))[0]?.text.match(/\b\d{6}\b/)?.[0]
  await page.goto('/sign-in')
  await page.getByLabel('Email address').fill(email)
  await page.getByRole('button', { name: 'Send me a code' }).click()
  await expect(page.getByRole('heading', { name: 'Check your email' })).toBeVisible()
  await fillInNext(page, 'Code', await codeFor(page, email, before))
}

/** Taps a slider at a value, as a finger does. */
export async function tap(page: Page, label: string, value: number): Promise<void> {
  const slider = page.getByRole('slider', { name: label })
  await slider.scrollIntoViewIfNeeded()
  const { width, height } = (await slider.boundingBox())!
  const thumb = height
  await slider.click({ position: { x: thumb / 2 + ((width - thumb) * value) / 10, y: height / 2 } })
  await expect(slider).toHaveAttribute('aria-valuetext', `${value} of 10`)
}

/** What the backend has stored, read through its API. */
export const checkinOf = async (page: Page, date: string): Promise<{ stress: number; mood: number } | null> =>
  (await read<{ days: { date: string; checkin: { stress: number; mood: number } | null }[] }>(page, '/api/checkins?days=14')).days.find((day) => day.date === date)?.checkin ?? null

export type Slot = { id: string; status: string; rating: number | null; activity: { id: string; name: string; kind: string; pillars: string[]; minutes: number } }
export const slotsOf = async (page: Page): Promise<Slot[]> => (await read<{ slots: Slot[] }>(page, '/api/plan/week')).slots

/** From the welcome screen to the first questionnaire. */
export async function join(page: Page, email = newEmail()): Promise<string> {
  await page.goto('/')
  await page.getByRole('link', { name: 'Get started' }).click()
  await page.getByText('Use of my data to run Alice').click()
  await page.getByText('Use of my health information').click()
  await page.getByRole('button', { name: 'Continue' }).click()
  await fillInNext(page, 'Year of birth', '1990')
  await page.getByRole('button', { name: 'Continue' }).click()
  await fillInNext(page, 'Email address', email)
  await page.getByRole('button', { name: 'Send me a code' }).click()
  await expect(page.getByRole('heading', { name: 'Check your email' })).toBeVisible()
  await fillInNext(page, 'Code', await codeFor(page, email))
  await expect(page).toHaveURL('/about-you')
  await page.getByRole('group', { name: 'How many days a week' }).getByRole('radio', { name: '4', exact: true }).check()
  await page.getByRole('group', { name: 'How many minutes' }).getByRole('radio', { name: '30', exact: true }).check()
  // Only asked when the backend offers the Calm Programme.
  const programme = page.getByRole('radio', { name: 'Yes, that would suit me' })
  if (await programme.isVisible()) await programme.check()
  await page.getByRole('button', { name: 'Continue' }).click()
  await expect(page).toHaveURL('/questionnaires')
  return email
}

/**
 * Answers what is asked now. `choose` picks the number of an answer, from 1; sliders move that many steps from the left.
 * It gets the address, which names the questionnaire, and the number and title of the question.
 */
export async function answerQuestionnaires(page: Page, choose: (question: string) => number = () => 2): Promise<void> {
  const main = page.locator('main')
  const asked = () => new URL(page.url()).pathname.startsWith('/questionnaires')
  // The number of the question and its title. The rest of the screen also changes while someone answers, and the address
  // changes before the screen does: on a slow computer, the button of the last screen would be pressed once more.
  const place = async () => `${(await main.innerText()).match(/Question \d+ of \d+/)} ${await page.getByRole('heading').allInnerTexts()}`
  const saving = page.getByRole('button', { name: 'Saving' })
  while (asked()) {
    if (await saving.isVisible()) {
      await expect(saving).toBeHidden()
      continue
    }
    const before = await place()
    const chosen = choose(`${page.url()} ${before}`)
    const start = page.getByRole('link', { name: /^(Start|Carry on)$/ }).or(page.getByRole('button', { name: 'Start', exact: true }))
    const slider = page.getByRole('slider')
    const radios = page.getByRole('radio')
    const [starts, slides, picks] = [await start.isVisible(), await slider.first().isVisible(), await radios.first().isVisible()]
    // The next screen can come up while this looks. Pressing something there would count as leaving the one before.
    if ((await place()) !== before) continue
    if (starts) {
      await start.click()
    } else if (slides) {
      for (const one of await slider.all()) {
        await one.press('Home')
        for (let step = 0; step < chosen; step++) await one.press('ArrowRight')
      }
      await page.getByRole('button', { name: /^(Next|Continue|Finish)$/ }).click()
    } else if (picks) {
      await radios.nth(chosen - 1).check({ force: true })
      // The last answer may have been on its way already, and then the next screen takes the button away.
      await page.getByRole('button', { name: /^(Next|Continue|Finish)$/ }).click().catch((error: unknown) => {
        if (asked()) throw error
      })
    } else {
      await page.keyboard.press(String(chosen))
    }
    await expect(async () => expect(await place()).not.toBe(before)).toPass({ timeout: 8000, intervals: [30] })
  }
}

type Export = { sections: { name: string; data: unknown }[] }
type Row = Record<string, unknown>

/** One section of the data export, which shows what the database holds. Needs a sign-in from the last 10 minutes. */
export const exported = async (page: Page, section: string): Promise<Record<string, Row[]>> =>
  (await read<Export>(page, '/api/privacy/export')).sections.find((one) => one.name === section)!.data as Record<string, Row[]>
