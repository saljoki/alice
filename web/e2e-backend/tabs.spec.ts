import { type Browser, type BrowserContext, expect, type Page, type Route, test } from '@playwright/test'
import { call, checkinOf, newUser, read, signIn, slotsOf, tap } from './support.ts'

// All tabs of a browser share one session. When it changes hands, no tab may show or save anything for the wrong person.

/** Joins on another device. */
async function somebodyElse(browser: Browser, options: Parameters<typeof newUser>[1] = {}): Promise<string> {
  const context = await browser.newContext()
  const email = await newUser(await context.newPage(), options)
  await context.close()
  return email
}

const newTab = async (context: BrowserContext, path: string): Promise<Page> => {
  const tab = await context.newPage()
  await tab.goto(path)
  return tab
}

const signOut = async (page: Page) => {
  await page.goto('/settings')
  await page.getByRole('button', { name: 'Sign out', exact: true }).click()
  await expect(page).toHaveURL('/welcome')
}

/** Without a word to the other tabs, as after 30 days or after “Sign out on all devices” on a phone. */
const sessionEnds = async (page: Page) => {
  expect((await call(page, 'POST', '/api/auth/sign-out')).status()).toBe(204)
  await page.goto('/')
  await expect(page).toHaveURL('/welcome')
}

const home = (page: Page) => page.getByRole('heading', { name: 'How is today?' })
const today = async (page: Page) => (await read<{ today: string }>(page, '/api/me')).today

test('an open questionnaire takes no more answers once somebody else has signed in', async ({ page, context, browser }) => {
  const next = await somebodyElse(browser, { until: 'questions' })
  await newUser(page, { until: 'questions' })
  const { next: open } = await read<{ next: string }>(page, '/api/assessments/due')
  const tab = await newTab(context, `/questionnaires/${open}`)
  await expect(tab.getByText(/^Question \d+ of \d+$/)).toBeVisible()
  await sessionEnds(page)
  await signIn(page, next)
  await expect(page).toHaveURL('/questionnaires')

  // The other tab shows what the second person sees, without waiting for a click.
  await expect(tab).toHaveURL('/questionnaires')
  await expect(tab.getByRole('heading', { name: 'First, some questions' })).toBeVisible()
})

test('a check-in that couldn’t be saved is never saved for somebody else', async ({ page, context, browser }) => {
  const next = await somebodyElse(browser)
  await newUser(page)
  const tab = await newTab(context, '/')
  await tab.route('**/api/checkins/*', (route) => route.abort())
  await tap(tab, 'Stress', 9)
  await tap(tab, 'Mood', 1)
  await expect(tab.getByRole('alert')).toContainText('isn’t saved yet')
  await tab.unroute('**/api/checkins/*')
  await sessionEnds(page)
  await signIn(page, next)
  await expect(home(page)).toBeVisible()
  await expect(home(tab)).toBeVisible()
  await expect(tab.getByRole('slider', { name: 'Stress' })).toHaveAttribute('aria-valuetext', 'Not answered yet')
  await tab.evaluate(() => document.dispatchEvent(new Event('visibilitychange', { bubbles: true })))
  await tab.waitForLoadState('networkidle')
  expect(await checkinOf(page, await today(page))).toBeNull()
})

test('a check-in that waits behind a slow one is never saved for somebody else', async ({ page, context, browser }) => {
  const next = await somebodyElse(browser)
  await newUser(page)
  const tab = await newTab(context, '/')
  const saves: Route[] = []
  await tab.route('**/api/checkins/*', (route) => (saves.push(route) > 1 ? route.continue() : undefined))
  await tap(tab, 'Stress', 9)
  await tap(tab, 'Mood', 1)
  await expect.poll(() => saves.length).toBe(1)
  await tap(tab, 'Mood', 2)
  await tab.waitForTimeout(1000)
  await signOut(page)
  await signIn(page, next)
  await expect(home(page)).toBeVisible()
  await saves[0]!.abort()
  await expect(home(tab)).toBeVisible()
  await tab.waitForLoadState('networkidle')
  expect(saves).toHaveLength(1)
  expect(await checkinOf(page, await today(page))).toBeNull()
})

async function openJournal(page: Page, context: BrowserContext): Promise<Page> {
  for (const { id } of await slotsOf(page)) {
    const { alternatives } = await read<{ alternatives: { id: string; kind: string }[] }>(page, `/api/plan/slots/${id}/alternatives`)
    const journal = alternatives.find(({ kind }) => kind === 'journal')
    if (!journal) continue
    await call(page, 'POST', `/api/plan/slots/${id}/swap`, { activityId: journal.id })
    const tab = await newTab(context, `/plan/${id}/session`)
    await tab.getByRole('button', { name: 'Start writing' }).click()
    await tab.getByRole('textbox').first().fill('Only for me')
    return tab
  }
  throw new Error('No journal to swap to')
}

test('words in a journal wait for the same person, and are gone when somebody else signs in', async ({ page, context, browser }) => {
  const next = await somebodyElse(browser)
  const first = await newUser(page, { focusAreas: ['calm'] })
  const tab = await openJournal(page, context)
  await signOut(page)
  await expect(tab.getByRole('dialog', { name: 'Leave without your words?' })).toBeVisible()

  await signIn(page, first)
  await expect(home(page)).toBeVisible()
  await tab.waitForLoadState('networkidle')
  await tab.getByRole('button', { name: 'Stay here' }).click()
  await expect(tab.getByRole('textbox').first()).toHaveValue('Only for me')

  await signOut(page)
  await expect(tab.getByRole('dialog', { name: 'Leave without your words?' })).toBeVisible()
  await signIn(page, next)
  await expect(home(page)).toBeVisible()
  await expect(tab.getByRole('textbox')).toHaveCount(0)
  await expect(tab.getByRole('dialog')).toHaveCount(0)
})

test('an activity finished after its owner signed out counts for them, and for nobody else', async ({ page, context, browser }) => {
  const next = await somebodyElse(browser)
  const first = await newUser(page, { focusAreas: ['calm'] })
  const tab = await openJournal(page, context)
  await signOut(page)
  await tab.getByRole('button', { name: 'Stay here' }).click()
  await tab.getByRole('button', { name: 'I’ve finished writing' }).click()
  await expect(tab.getByRole('alert')).toContainText('Alice saves it on your next visit')
  await signIn(page, first)
  await expect(page.getByRole('heading', { name: '1 of 3 this week' })).toBeVisible()
  expect((await slotsOf(page)).filter(({ status }) => status === 'done')).toHaveLength(1)

  await signOut(page)
  const sent: string[] = []
  context.on('request', (request) => request.url().includes('/complete') && sent.push(request.url()))
  await signIn(page, next)
  await expect(home(page)).toBeVisible()
  await page.waitForLoadState('networkidle')
  expect(sent).toEqual([])
})

test('SOS stays open when somebody else signs in, but what the first person felt isn’t theirs', async ({ page, context, browser }) => {
  const next = await somebodyElse(browser)
  await newUser(page)
  const tab = await newTab(context, '/')
  await tab.getByRole('link', { name: /^SOS/ }).filter({ visible: true }).click()
  await tap(tab, 'Stress before you start', 9)
  await signOut(page)
  await expect(tab.getByRole('slider', { name: 'Stress before you start' })).toHaveAttribute('aria-valuetext', 'Not answered yet')
  await signIn(page, next)
  await expect(home(page)).toBeVisible()
  await expect(tab.getByRole('dialog', { name: 'SOS' })).toBeVisible()
  await tab.getByRole('button', { name: 'Close' }).click()
  await expect(home(tab)).toBeVisible()
})

test('an SOS exercise that runs while somebody else signs in goes on, and isn’t on their record', async ({ page, context, browser }) => {
  const next = await somebodyElse(browser)
  await newUser(page)
  const tab = await newTab(context, '/')
  await tab.getByRole('link', { name: /^SOS/ }).filter({ visible: true }).click()
  await tap(tab, 'Stress before you start', 9)
  await tab.getByRole('button', { name: /^Start/ }).click()
  await signOut(page)
  await signIn(page, next)
  await expect(home(page)).toBeVisible()
  await tab.waitForLoadState('networkidle')
  const sent: string[] = []
  tab.on('request', (request) => request.url().endsWith('/api/sos/uses') && sent.push(request.postData() ?? ''))
  await tab.getByRole('button', { name: 'Stop here' }).click()
  await tap(tab, 'Stress right now', 3)
  await tab.getByRole('button', { name: 'Go back' }).click()
  await expect(home(tab)).toBeVisible()
  await tab.waitForLoadState('networkidle')
  expect(sent).toEqual([])
})
