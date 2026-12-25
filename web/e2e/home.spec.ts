import { expect, type Page, type Route, test } from '@playwright/test'
import { expectFitsNarrowPhone, expectGoodScreen, open } from './support.ts'

const slider = (page: Page, name: string) => page.getByRole('slider', { name })
/** Answers a slider with one tap. `part` runs from 0 on the left to 1 on the right. */
const tap = async (page: Page, name: string, part: number) => {
  const target = slider(page, name)
  await target.scrollIntoViewIfNeeded()
  const box = (await target.boundingBox())!
  await target.click({ position: { x: Math.min(box.width - 4, Math.max(4, box.width * part)), y: box.height / 2 } })
}
const saved = (page: Page) => page.waitForResponse((response) => response.url().includes('/api/checkins/') && response.request().method() === 'PUT')

// A route that is still answering when a test ends would fail that test.
test.afterEach(({ page }) => page.unrouteAll({ behavior: 'ignoreErrors' }))

test('two taps check in, and it saves itself once', async ({ page }) => {
  await open(page, 'home')
  let saves = 0
  page.on('request', (request) => {
    if (request.method() === 'PUT') saves++
  })
  const answer = saved(page)
  await tap(page, 'Stress', 0)
  await tap(page, 'Mood', 1)
  expect((await answer).request().postDataJSON()).toMatchObject({ stress: 0, mood: 10 })
  await expect(page.getByText('Thanks for checking in.')).toBeVisible()
  await page.waitForTimeout(2500)
  expect(saves).toBe(1)
  // The day joins the trend, and it is still there after coming back.
  await page.getByText('See this as a table').click()
  await expect(page.getByRole('row').nth(1)).toContainText('0')
  await page.reload()
  await expect(slider(page, 'Mood')).toHaveAttribute('aria-valuetext', '10 of 10')
})

test('a check-in works by keyboard and can be changed the same day', async ({ page }) => {
  await open(page, 'home')
  await slider(page, 'Stress').focus()
  await page.keyboard.press('ArrowRight')
  await page.keyboard.press('Tab')
  const first = saved(page)
  await page.keyboard.press('ArrowRight')
  await page.keyboard.press('ArrowRight')
  expect((await first).request().postDataJSON()).toMatchObject({ stress: 5, mood: 6 })
  const second = saved(page)
  await page.keyboard.press('ArrowLeft')
  expect((await second).request().postDataJSON()).toMatchObject({ stress: 5, mood: 5 })
})

test('two taps on the exact middle count as answers too', async ({ page }) => {
  await open(page, 'home')
  await slider(page, 'Stress').click()
  await slider(page, 'Mood').click()
  await expect(page.getByText('Thanks for checking in.')).toBeVisible({ timeout: 1500 })
  await page.reload()
  await expect(slider(page, 'Stress')).toHaveAttribute('aria-valuetext', '5 of 10')
})

test('leaving straight after the second slider still saves', async ({ page }) => {
  await open(page, 'home')
  await tap(page, 'Stress', 0.5)
  await tap(page, 'Mood', 0.5)
  const answer = saved(page)
  await page.getByRole('link', { name: 'History' }).click()
  expect((await answer).ok()).toBe(true)
})

test('a check-in that can’t be saved says so and keeps the answers', async ({ page }) => {
  await open(page, 'home')
  await page.route('**/api/checkins/*', (route) => route.abort())
  await tap(page, 'Stress', 0)
  await tap(page, 'Mood', 1)
  await expect(page.getByRole('alert')).toContainText('isn’t saved yet')
  await expect(slider(page, 'Stress')).toHaveAttribute('aria-valuetext', '0 of 10')
  await page.unroute('**/api/checkins/*')
  await page.getByRole('button', { name: 'Try again' }).click()
  await expect(page.getByText('Thanks for checking in.')).toBeVisible()
})

test('after midnight, a check-in moves on to the new day', async ({ page }) => {
  await open(page, 'home')
  await page.route('**/api/checkins/*', (route) =>
    route.fulfill({ status: 422, contentType: 'application/problem+json', body: JSON.stringify({ status: 422, code: 'invalid_date' }) }),
  )
  const again = page.waitForResponse((response) => response.url().includes('/api/checkins?days'))
  await tap(page, 'Stress', 0)
  await tap(page, 'Mood', 1)
  expect((await again).ok()).toBe(true)
})

test('lasting high stress brings up help, and a card stays on Home (S2)', async ({ page }) => {
  await open(page, 'distress')
  await expect(page.getByRole('heading', { name: 'Talk to someone' })).toHaveCount(0)
  await tap(page, 'Stress', 1)
  await tap(page, 'Mood', 0)
  await expect(page.getByRole('dialog').getByRole('heading', { name: 'Talk to someone' })).toBeFocused()
  await page.getByRole('button', { name: 'Continue' }).click()
  await expect(page).toHaveURL('/')
  await expect(page.getByRole('region', { name: 'Talk to someone' })).toBeVisible()
  await expect(slider(page, 'Stress')).toHaveAttribute('aria-valuetext', '10 of 10')
  await expectGoodScreen(page)
  await page.getByRole('link', { name: 'See who you can talk to' }).click()
  await expect(page.getByRole('link', { name: 'Call 116 123' })).toBeVisible()
})

test('the trend leaves missed days blank, in the picture and in the table', async ({ page }) => {
  await open(page, 'home')
  const trend = page.getByRole('region', { name: 'Your last 14 days' })
  // Two missed days and today: three separate lines for each of the two pictures.
  await expect(trend.locator('polyline')).toHaveCount(6)
  await trend.getByText('See this as a table').click()
  await expect(trend.getByRole('row')).toHaveCount(15)
  await expect(trend.getByRole('row').filter({ hasText: 'No check-in' })).toHaveCount(3)
  await expectGoodScreen(page)
  await expectFitsNarrowPhone(page)
})

test('this week shows as a count of what was planned', async ({ page }) => {
  await open(page, 'home')
  const week = page.getByRole('region', { name: '1 of 3 this week' })
  await expect(week.getByRole('listitem')).toHaveCount(3)
  await week.getByRole('link', { name: 'Breathing meditation' }).click()
  await expect(page.getByRole('heading', { level: 1, name: 'Breathing meditation' })).toBeFocused()
})

test('without a plan, Home offers to choose one', async ({ page }) => {
  await open(page, 'core-only')
  await expect(slider(page, 'Stress')).toBeVisible()
  await expectGoodScreen(page)
  await page.getByRole('link', { name: 'Choose a plan' }).click()
  await expect(page).toHaveURL('/settings/plan')
})

test('on a programme, Home leads to the next session', async ({ page }) => {
  await open(page, 'calm')
  await expect(page.getByText('Week 2 of 8')).toBeVisible()
  await expect(page.getByRole('link', { name: 'Open Sitting with the breath' })).toHaveAttribute('href', '/programme/sessions/W2-S2')
})

test('questions that are due and a new suggestion wait on Home', async ({ page }) => {
  await open(page, 'week-4')
  await expect(page.getByText('36 questions')).toBeVisible()
  await expect(page.getByRole('link', { name: 'Answer them' })).toHaveAttribute('href', '/questionnaires')
  await open(page, 'reoffer')
  await expect(page.getByRole('link', { name: 'Have a look' })).toHaveAttribute('href', '/your-plan')
})

test('one part of Home failing leaves the rest working', async ({ page }) => {
  await page.goto('/?mock=home&mock-fail=/plan')
  await expect(page.getByRole('alert')).toContainText('Try again')
  await expect(slider(page, 'Stress')).toBeVisible()
  await page.context().addCookies([{ name: 'MOCK-FAIL', value: '', url: page.url() }])
  await page.getByRole('button', { name: 'Try again' }).click()
  await expect(page.getByRole('region', { name: '1 of 3 this week' })).toBeVisible()
})

test('history shows past activities, older ones on request, and an empty state', async ({ page }) => {
  await page.route('**/api/history*', (route) => {
    const before = new URL(route.request().url()).searchParams.get('before')
    const items = Array.from({ length: before ? 3 : 20 }, (_, index) => ({
      id: `${before ?? 'a'}-${index}`, activityName: before ? 'Older' : 'Newer', pillars: ['calm'], completedOn: '2026-03-02', minutes: 1, rating: null,
    }))
    return route.fulfill({ json: { items } })
  })
  await open(page, 'home', '/history')
  await expect(page.getByRole('heading', { name: 'Newer' })).toHaveCount(20)
  await expect(page.getByText('Monday 2 March, 1 minute', { exact: true }).first()).toBeVisible()
  await page.getByRole('button', { name: 'Show earlier ones' }).click()
  await expect(page.getByRole('heading', { name: 'Older' })).toHaveCount(3)
  await expect(page.getByRole('button', { name: 'Show earlier ones' })).toHaveCount(0)

  await page.unroute('**/api/history*')
  await page.route('**/api/history*', (route) => route.fulfill({ json: { items: [] } }))
  await page.reload()
  await expect(page.getByText('Activities you finish show up here.')).toBeVisible()
})

test('a second try to save a check-in keeps the moment it was given, so midnight can’t lose it', async ({ page }) => {
  await open(page, 'home')
  await page.route('**/api/checkins/*', (route) => route.abort())
  const first = page.waitForRequest((request) => request.method() === 'PUT')
  await slider(page, 'Stress').click()
  await slider(page, 'Mood').click()
  const one = (await first).postDataJSON()
  await expect(page.getByRole('alert')).toBeVisible()
  await page.unroute('**/api/checkins/*')
  const second = page.waitForRequest((request) => request.method() === 'PUT')
  await page.getByRole('button', { name: 'Try again' }).click()
  expect((await second).postDataJSON()).toEqual(one)
})

test('the help card goes when a check-in ends what brought it (S2)', async ({ page }) => {
  await open(page, 'help-card')
  const card = page.getByRole('region', { name: 'Talk to someone' })
  await expect(card).toBeVisible()
  await page.route('**/api/safety/card', (route) => route.fulfill({ json: { show: false } }))
  await slider(page, 'Stress').click()
  await slider(page, 'Mood').click()
  await expect(page.getByText('Thanks for checking in.')).toBeVisible()
  await expect(card).toHaveCount(0)
})

test('the help card shows when the backend can’t say (D-38)', async ({ page }) => {
  await page.goto('/?mock=home&mock-fail=/safety/card')
  await expect(page.getByRole('region', { name: 'Talk to someone' })).toBeVisible()
})

test('a tap on the trend shows that day and keeps showing it', async ({ page, hasTouch }) => {
  test.skip(!hasTouch)
  await open(page, 'home')
  const day = page.locator('.trend-day').nth(4)
  await day.scrollIntoViewIfNeeded()
  const box = (await day.boundingBox())!
  await page.touchscreen.tap(box.x + box.width / 2, box.y + 20)
  await expect(page.locator('.trend-reading')).toContainText('stress')
  await page.waitForTimeout(300)
  await expect(page.locator('.trend-reading')).toContainText('stress')
})

test('high stress and then SOS at once: help comes up, and SOS is still there after it', async ({ page }) => {
  await open(page, 'distress')
  await tap(page, 'Stress', 1)
  await tap(page, 'Mood', 0)
  await page.getByRole('link', { name: /^SOS/ }).filter({ visible: true }).click()
  await page.getByRole('button', { name: 'Continue' }).click()
  await expect(page.getByRole('heading', { name: 'Take a moment' })).toBeVisible()
  await page.getByRole('button', { name: 'Close' }).click()
  await expect(page.getByRole('region', { name: 'Talk to someone' })).toBeVisible()
})

test('after two failed saves, the second try sends the newest answer', async ({ page }) => {
  await open(page, 'home')
  let failing = true
  // The first save hangs for a while, so that the second one waits behind it.
  await page.route('**/api/checkins/*', async (route) => {
    if (!failing) return route.continue()
    await new Promise((resolve) => setTimeout(resolve, 1500))
    await route.abort()
  })
  const first = page.waitForRequest((request) => request.method() === 'PUT')
  await tap(page, 'Stress', 0)
  await tap(page, 'Mood', 0.5)
  await first
  await tap(page, 'Stress', 1)
  await expect(page.getByRole('alert')).toContainText('isn’t saved yet')
  failing = false
  const again = saved(page)
  await page.getByRole('button', { name: 'Try again' }).click()
  expect((await again).request().postDataJSON()).toMatchObject({ stress: 10, mood: 5 })
  await expect(page.getByText('Thanks for checking in.')).toBeVisible()
  await page.reload()
  await expect(slider(page, 'Stress')).toHaveAttribute('aria-valuetext', '10 of 10')
})

test('a check-in whose save fails after leaving Home is still there on return, and goes out again', async ({ page }) => {
  await open(page, 'home')
  await page.route('**/api/checkins/*', (route) => route.abort())
  const failed = page.waitForEvent('requestfailed')
  await tap(page, 'Stress', 0)
  await tap(page, 'Mood', 1)
  await page.getByRole('link', { name: 'Plan', exact: true }).click()
  await failed
  await page.getByRole('link', { name: 'Home', exact: true }).click()
  await expect(slider(page, 'Stress')).toHaveAttribute('aria-valuetext', '0 of 10')
  await expect(page.getByRole('alert')).toContainText('isn’t saved yet')
  const failedAgain = page.waitForEvent('requestfailed')
  await page.getByRole('link', { name: 'Plan', exact: true }).click()
  await failedAgain

  await page.unroute('**/api/checkins/*')
  const answer = saved(page)
  await page.getByRole('link', { name: 'Home', exact: true }).click()
  expect((await answer).request().postDataJSON()).toMatchObject({ stress: 0, mood: 10 })
  await expect(page.getByText('Thanks for checking in.')).toBeVisible()
})

test('a read that is older than a save doesn’t bring the old answer back', async ({ page }) => {
  await open(page, 'home')
  await slider(page, 'Stress').click()
  await slider(page, 'Mood').click()
  await expect(page.getByText('Thanks for checking in.')).toBeVisible()
  // Answered before the save is stored, and on its way for longer.
  await page.route('**/api/checkins?days*', async (route) => {
    const old = await route.fetch()
    await new Promise((resolve) => setTimeout(resolve, 900))
    await route.fulfill({ response: old })
  }, { times: 1 })
  await page.route('**/api/checkins/*', async (route) => {
    await new Promise((resolve) => setTimeout(resolve, 300))
    await route.continue()
  })
  const answer = saved(page)
  await tap(page, 'Stress', 1)
  // The visibility listener of the card sends at once, and coming back to the window reads everything again.
  await page.evaluate(() => document.dispatchEvent(new Event('visibilitychange', { bubbles: true })))
  await answer
  await page.waitForTimeout(1200)
  await expect(slider(page, 'Stress')).toHaveAttribute('aria-valuetext', '10 of 10')
})

test('only what is stored counts as saved, and half a check-in goes out with the half from another window', async ({ page, context }) => {
  await open(page, 'home')
  await tap(page, 'Stress', 1)
  const other = await context.newPage()
  await other.goto('/')
  await tap(other, 'Stress', 0.3)
  await tap(other, 'Mood', 0.5)
  await expect(other.getByText('Thanks for checking in.')).toBeVisible()
  const answer = saved(page)
  await page.evaluate(() => document.dispatchEvent(new Event('visibilitychange', { bubbles: true })))
  await expect(slider(page, 'Mood')).toHaveAttribute('aria-valuetext', '5 of 10')
  await expect(page.getByText('Thanks for checking in.')).toHaveCount(0)
  expect((await answer).request().postDataJSON()).toMatchObject({ stress: 10, mood: 5 })
  await expect(page.getByText('Thanks for checking in.')).toBeVisible()
})

test('trying again keeps the focus on the check-in', async ({ page }) => {
  await open(page, 'home')
  await page.route('**/api/checkins/*', (route) => route.abort(), { times: 1 })
  await slider(page, 'Stress').click()
  await slider(page, 'Mood').click()
  await page.getByRole('button', { name: 'Try again' }).press('Enter')
  await expect(page.getByText('Thanks for checking in.')).toBeVisible()
  await expect(page.getByRole('heading', { name: 'How is today?' })).toBeFocused()
})

test('help that comes late opens over the screen the user is on by then, and their words stay (S2)', async ({ page }) => {
  await open(page, 'distress')
  const held: Route[] = []
  await page.route('**/api/checkins/*', (route) => void held.push(route))
  await page.route('**/api/plan/slots/*/session', async (route) => {
    const response = await route.fetch()
    const session = (await response.json()) as { activity: object }
    await route.fulfill({ response, json: { ...session, activity: { ...session.activity, kind: 'journal' }, prompts: ['One good thing'] } })
  })
  await tap(page, 'Stress', 1)
  await tap(page, 'Mood', 0)
  await page.getByRole('region', { name: 'this week' }).getByRole('listitem').last().getByRole('link').click()
  await page.getByRole('button', { name: 'Start writing' }).click()
  await page.getByRole('textbox').first().fill('Tea with Sam')
  await held[0]!.continue()
  await expect(page.getByRole('dialog').getByRole('heading', { name: 'Talk to someone' })).toBeVisible()
  await page.getByRole('button', { name: 'Continue' }).click()
  await expect(page.getByRole('textbox').first()).toHaveValue('Tea with Sam')
})
