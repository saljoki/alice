import { expect, type Page, test } from '@playwright/test'
import { backendTime, call, newUser, read, signIn, type Slot, slotsOf, travel, watchForErrors } from './support.ts'

type Past = { id: string; activityName: string; completedOn: string; minutes: number; rating: number | null }
const historyOf = async (page: Page) => (await read<{ items: Past[] }>(page, '/api/history')).items

/** Time passes on the screen. The player counts by the clock. */
const minutesPass = async (page: Page, minutes: number) => page.clock.setSystemTime((await page.evaluate(() => Date.now())) + minutes * 60_000)

const ofKind = async (page: Page, kind: string) => (await slotsOf(page)).find((slot) => slot.activity.kind === kind)!
const row = (page: Page, slot: Slot) => page.getByRole('listitem').filter({ has: page.getByRole('heading', { name: slot.activity.name }) })
const open = async (page: Page, slot: Slot) => {
  await page.goto('/plan')
  await row(page, slot).getByRole('link', { name: 'Open' }).click()
  await expect(page.getByRole('heading', { level: 1, name: slot.activity.name })).toBeVisible()
}

/** Swaps the first planned activity for one of this kind. */
async function swapFor(page: Page, kind: string): Promise<Slot> {
  for (const slot of await slotsOf(page)) {
    const { alternatives } = await read<{ alternatives: Slot['activity'][] }>(page, `/api/plan/slots/${slot.id}/alternatives`)
    const wanted = alternatives.find((one) => one.kind === kind)
    if (!wanted) continue
    await page.goto(`/plan/${slot.id}/swap`)
    await page.getByRole('button', { name: `Choose ${wanted.name}` }).click()
    await expect(page.getByText(`${wanted.name} is now part of your week.`)).toBeVisible()
    return (await slotsOf(page)).find((one) => one.id === slot.id)!
  }
  throw new Error(`Nothing of kind ${kind} to swap to`)
}

test('a breathing exercise, from opening it to doing it again', async ({ page }) => {
  const errors = watchForErrors(page)
  await newUser(page)
  const slot = await ofKind(page, 'breathing')
  await open(page, slot)
  await page.getByRole('button', { name: 'Start' }).click()
  await minutesPass(page, 1)
  await page.getByRole('button', { name: 'Pause or stop' }).click()
  await minutesPass(page, 2)
  await page.getByRole('button', { name: 'Carry on' }).click()
  await expect(page.getByText(/^(4:0\d|3:5\d) left$/)).toBeVisible()
  await minutesPass(page, slot.activity.minutes)
  await expect(page.getByRole('heading', { name: 'All done' })).toBeVisible()
  await expect(page.getByRole('heading', { name: '1 of 3 this week' })).toBeVisible()
  await page.getByRole('radio', { name: '4', exact: true }).check({ force: true })
  await expect(page.getByText('Thanks, that’s saved.')).toBeVisible()
  await page.getByRole('button', { name: 'Back to this week' }).click()
  await expect(row(page, slot).getByText('Rated 4 of 5')).toBeVisible()

  // The backend's clock hasn't moved, and it refuses usage events from the future.
  await page.clock.setSystemTime(await backendTime(page))
  await row(page, slot).getByRole('link', { name: 'Do it again' }).click()
  await page.getByRole('button', { name: 'Start' }).click()
  await minutesPass(page, 6)
  await expect(page.getByRole('heading', { name: '1 of 3 this week' })).toBeVisible()
  await expect(page.getByText('2 activities since you started')).toBeVisible()
  expect((await historyOf(page)).map((one) => [one.activityName, one.minutes, one.rating])).toEqual([
    [slot.activity.name, slot.activity.minutes, 4],
    [slot.activity.name, slot.activity.minutes, 4],
  ])
  await page.goto('/history')
  await expect(page.getByText('Rated 4 of 5')).toHaveCount(2)
  expect(errors).toEqual([])
})

test('a walk counts the minutes the user says', async ({ page }) => {
  const errors = watchForErrors(page)
  await newUser(page)
  const slot = await ofKind(page, 'away')
  await open(page, slot)
  await page.getByRole('button', { name: 'Start' }).click()
  await minutesPass(page, 12)
  await expect(page.getByRole('timer')).toContainText('12:0')
  await page.getByRole('button', { name: 'I’m back' }).click()
  await expect(page.getByLabel('How many minutes did you walk?')).toHaveValue('12')
  await page.getByLabel('How many minutes did you walk?').fill('25')
  await page.getByRole('button', { name: 'Save' }).click()
  await expect(page.getByRole('heading', { name: '1 of 3 this week' })).toBeVisible()
  expect((await historyOf(page)).map((one) => one.minutes)).toEqual([25])
  expect(errors).toEqual([])
})

test('a guided activity can be stopped, reloaded and finished later', async ({ page }) => {
  const errors = watchForErrors(page)
  await newUser(page)
  const slot = await ofKind(page, 'guided')
  await open(page, slot)
  await page.getByRole('button', { name: 'Start' }).click()
  await page.getByRole('button', { name: 'Next' }).click()
  await expect(page.getByText(/^Step 2 of/)).toBeVisible()
  await page.getByRole('button', { name: 'Pause or stop' }).click()
  await page.getByRole('button', { name: 'End here' }).click()
  await expect(page.getByRole('heading', { name: 'That’s fine for today' })).toBeVisible()
  await page.getByRole('link', { name: 'Back to this week' }).click()
  await expect(page.getByRole('heading', { name: '0 of 3 this week' })).toBeVisible()
  expect(await historyOf(page)).toEqual([])

  await row(page, slot).getByRole('link', { name: 'Open' }).click()
  await page.getByRole('button', { name: 'Start' }).click()
  await page.getByRole('button', { name: 'Next' }).click()
  await page.reload()
  await page.getByRole('button', { name: 'Start' }).click()
  await minutesPass(page, slot.activity.minutes)
  await expect(page.getByRole('heading', { name: '1 of 3 this week' })).toBeVisible()
  expect(await historyOf(page)).toHaveLength(1)
  expect(errors).toEqual([])
})

test('a journal keeps its words on the page', async ({ page }) => {
  const errors = watchForErrors(page)
  const sent: string[] = []
  page.on('request', (request) => sent.push(request.postData() ?? ''))
  await newUser(page)
  const slot = await swapFor(page, 'journal')
  await open(page, slot)
  await page.getByRole('button', { name: 'Start writing' }).click()
  await page.getByRole('textbox').first().fill('The heron by the canal')
  await page.goBack()
  await expect(page.getByRole('heading', { name: 'Leave without your words?' })).toBeVisible()
  await page.getByRole('button', { name: 'Stay here' }).click()
  await page.getByRole('link', { name: 'I need more help' }).click()
  await page.getByRole('button', { name: 'Close' }).click()
  await expect(page.getByRole('textbox').first()).toHaveValue('The heron by the canal')
  await page.getByRole('button', { name: 'I’ve finished writing' }).click()
  await expect(page.getByRole('heading', { name: '1 of 3 this week' })).toBeVisible()
  await page.getByRole('button', { name: 'Back to this week' }).click()
  await page.getByRole('button', { name: 'Leave' }).click()
  await expect(page).toHaveURL('/plan')
  expect(sent.join()).not.toContain('heron')
  expect(await historyOf(page)).toHaveLength(1)
  expect(errors).toEqual([])
})

test('signing out in another window doesn’t take away the words in a journal', async ({ page, context }) => {
  await newUser(page)
  await open(page, await swapFor(page, 'journal'))
  await page.getByRole('button', { name: 'Start writing' }).click()
  await page.getByRole('textbox').first().fill('The heron by the canal')
  const other = await context.newPage()
  await other.goto('/settings')
  await other.getByRole('button', { name: 'Sign out', exact: true }).click()
  await expect(page.getByRole('heading', { name: 'Leave without your words?' })).toBeVisible()
  await page.getByRole('button', { name: 'Stay here' }).click()
  await expect(page.getByRole('textbox').first()).toHaveValue('The heron by the canal')
})

test('skipping and swapping can both be taken back', async ({ page }) => {
  const errors = watchForErrors(page)
  await newUser(page)
  const breathing = await ofKind(page, 'breathing')
  await page.goto('/plan')
  await row(page, breathing).getByRole('button', { name: 'Skip' }).click()
  await page.getByRole('button', { name: 'Keep it' }).click()
  await row(page, breathing).getByRole('button', { name: 'Skip' }).click()
  await page.getByRole('button', { name: 'Skip it' }).click()
  await expect(row(page, breathing).getByText('Skipped')).toBeVisible()
  await page.reload()
  await row(page, breathing).getByRole('link', { name: 'Do it after all' }).click()
  await page.getByRole('button', { name: 'Start' }).click()
  await minutesPass(page, breathing.activity.minutes + 1)
  await expect(page.getByRole('heading', { name: '1 of 3 this week' })).toBeVisible()

  // To an activity for another focus area, and back to the one that was planned.
  const walk = await ofKind(page, 'away')
  const swapTo = async (from: string, to: RegExp) => {
    await page.goto('/plan')
    await page.getByRole('link', { name: `Swap ${from}` }).click()
    await expect(page.getByText(`What would you like to do instead of ${from}?`)).toBeVisible()
    await page.getByRole('button', { name: to }).first().click()
    await expect(page).toHaveURL('/plan')
    return (await slotsOf(page)).find((slot) => slot.id === walk.id)!
  }
  const swapped = await swapTo(walk.activity.name, /^Choose (?!Walking)/)
  expect(swapped.activity.pillars).not.toContain('move')
  const back = await swapTo(swapped.activity.name, new RegExp(`^Choose ${walk.activity.name}$`))
  expect(back.activity.name).toBe(walk.activity.name)
  expect(back.status).toBe('planned')
  expect(errors).toEqual([])
})

test('a finished activity is not lost when saving it fails', async ({ page }) => {
  await newUser(page)
  const slot = await ofKind(page, 'breathing')
  await open(page, slot)
  await page.getByRole('button', { name: 'Start' }).click()
  await page.route('**/complete', (route) => route.abort())
  await minutesPass(page, 6)
  await expect(page.getByText('This isn’t saved yet.')).toBeVisible()
  await page.unroute('**/complete')
  await page.getByRole('button', { name: 'Try again' }).click()
  await expect(page.getByRole('heading', { name: '1 of 3 this week' })).toBeVisible()
  expect(await historyOf(page)).toHaveLength(1)
})

test('an activity finished offline counts on its own day, even if the page was closed', async ({ page, context }) => {
  const email = await newUser(page)
  const { today } = await read<{ today: string }>(page, '/api/me')
  const slot = await ofKind(page, 'breathing')
  await open(page, slot)
  await page.getByRole('button', { name: 'Start' }).click()
  await page.route('**/complete', (route) => route.abort())
  await minutesPass(page, slot.activity.minutes + 1)
  await expect(page.getByText('This isn’t saved yet.')).toBeVisible()
  await page.close()

  // Two days later, and the session has ended meanwhile.
  const later = await context.newPage()
  await travel(later, { days: 2 })
  expect(await historyOf(later)).toEqual([])
  await call(later, 'POST', '/api/auth/sign-out')
  await later.goto('/')
  await expect(later).toHaveURL('/welcome')
  await signIn(later, email)
  await expect(later.getByRole('heading', { name: 'How is today?' })).toBeVisible()
  await expect.poll(async () => (await historyOf(later)).map((one) => [one.activityName, one.completedOn])).toEqual([[slot.activity.name, today]])
  await later.reload()
  await expect(later.getByRole('heading', { name: 'How is today?' })).toBeVisible()
  await expect(later.getByText('1 activity since you started')).toBeVisible()
  expect(await historyOf(later)).toHaveLength(1)
  expect(await later.evaluate(() => localStorage.getItem('alice.finished-activities'))).toBeNull()
})

test('an activity counts as what it was, even if another window swaps it meanwhile', async ({ page }) => {
  const errors = watchForErrors(page)
  await newUser(page)
  const slot = await ofKind(page, 'breathing')
  await open(page, slot)
  await page.getByRole('button', { name: 'Start' }).click()
  const { alternatives } = await read<{ alternatives: Slot['activity'][] }>(page, `/api/plan/slots/${slot.id}/alternatives`)
  expect((await call(page, 'POST', `/api/plan/slots/${slot.id}/swap`, { activityId: alternatives[0]?.id })).ok()).toBe(true)
  await minutesPass(page, slot.activity.minutes + 1)
  await expect(page.getByRole('heading', { name: '1 of 3 this week' })).toBeVisible()
  await page.getByRole('radio', { name: '4', exact: true }).check({ force: true })
  await expect(page.getByText('Thanks, that’s saved.')).toBeVisible()
  expect((await historyOf(page)).map((one) => [one.activityName, one.rating])).toEqual([[slot.activity.name, 4]])
  expect((await slotsOf(page)).find((one) => one.id === slot.id)).toMatchObject({ status: 'done', activity: { id: slot.activity.id } })
  expect(errors).toEqual([])
})

test('another focus, no plan at all, and back again', async ({ page }) => {
  const errors = watchForErrors(page)
  await newUser(page)
  const breathing = await ofKind(page, 'breathing')
  await open(page, breathing)
  await page.getByRole('button', { name: 'Start' }).click()
  await minutesPass(page, breathing.activity.minutes + 1)
  await expect(page.getByRole('heading', { name: '1 of 3 this week' })).toBeVisible()

  await page.goto('/settings/plan')
  await page.getByRole('radio', { name: /^Calm/ }).check({ force: true })
  await page.getByRole('button', { name: 'Save plan' }).click()
  await expect(page.getByText('Saved. Your week follows this focus now.')).toBeVisible()
  await page.getByRole('link', { name: 'Plan', exact: true }).click()
  await expect(page.getByRole('heading', { name: '1 of 3 this week' })).toBeVisible()
  await expect(row(page, breathing).getByText('Done', { exact: true })).toBeVisible()
  const calmWeek = await slotsOf(page)

  await page.goto('/settings/plan')
  await page.getByRole('radio', { name: /^No plan for now/ }).check({ force: true })
  await page.getByRole('button', { name: 'Save plan' }).click()
  await expect(page.getByText('You can choose a plan again at any time.')).toBeVisible()
  await page.getByRole('link', { name: 'Home', exact: true }).click()
  await expect(page.getByRole('heading', { name: 'How is today?' })).toBeVisible()
  await expect(page.getByText('this week')).toHaveCount(0)
  expect(await historyOf(page)).toHaveLength(1)

  await page.goto('/settings/plan')
  await page.getByRole('radio', { name: /^A flexible week/ }).check({ force: true })
  await page.getByRole('radio', { name: /^Calm/ }).check({ force: true })
  await page.getByRole('button', { name: 'Save plan' }).click()
  await expect(page.getByText('Saved. Your week follows this focus now.')).toBeVisible()
  expect(await slotsOf(page)).toEqual(calmWeek)
  expect(errors).toEqual([])
})

test('the history goes back page by page', async ({ page }) => {
  await newUser(page)
  const breathing = await ofKind(page, 'breathing')
  for (let count = 0; count < 23; count++) {
    await call(page, 'POST', `/api/plan/slots/${breathing.id}/complete`, { completionId: crypto.randomUUID(), durationSeconds: 60 * (count + 1), stoppedEarly: false })
  }
  await page.goto('/history')
  const items = page.getByRole('listitem').filter({ hasText: breathing.activity.name })
  await expect(items).toHaveCount(20)
  await expect(items.first()).toContainText('23 minutes')
  await page.getByRole('button', { name: 'Show earlier ones' }).click()
  await expect(items).toHaveCount(23)
  await expect(items.last()).toContainText('1 minute')
  await expect(page.getByRole('button', { name: 'Show earlier ones' })).toHaveCount(0)
  await page.goto('/')
  await expect(page.getByText('23 activities since you started')).toBeVisible()
})

test('what was decided in one window is explained in the other', async ({ page, context }) => {
  await newUser(page, { until: 'offer' })
  await page.goto('/')
  const other = await context.newPage()
  await other.goto('/')
  await expect(other.getByRole('button', { name: 'Not now' })).toBeVisible()
  await page.getByRole('button', { name: 'Start this plan' }).click()
  await expect(page.getByRole('heading', { name: '0 of 3 this week' })).toBeVisible()
  await other.getByRole('button', { name: 'Not now' }).click()
  await expect(other.getByText('Your plan stays as it is.')).toBeVisible()
  await other.getByRole('link', { name: 'Go to Home' }).click()
  await expect(other.getByRole('heading', { name: '0 of 3 this week' })).toBeVisible()

  const breathing = await ofKind(page, 'breathing')
  await other.goto('/plan')
  await expect(row(other, breathing).getByRole('button', { name: 'Skip' })).toBeVisible()
  await call(page, 'POST', `/api/plan/slots/${breathing.id}/complete`, { completionId: crypto.randomUUID(), durationSeconds: 300, stoppedEarly: false })
  await row(other, breathing).getByRole('button', { name: 'Skip' }).click()
  await other.getByRole('button', { name: 'Skip it' }).click()
  await expect(other.getByText('This has changed in the meantime, maybe in another window.')).toBeVisible()
  await other.getByRole('button', { name: 'Keep it' }).click()
  await expect(row(other, breathing).getByText('Done', { exact: true })).toBeVisible()
})
