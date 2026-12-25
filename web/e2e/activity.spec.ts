import { expect, type Page, type Request, test } from '@playwright/test'
import { expectFitsNarrowPhone, expectGoodScreen, freezeClock, open } from './support.ts'

const api = (page: Page, method: string, path: string, body?: unknown) =>
  page.evaluate(
    async ([verb, url, json]) => {
      const token = document.cookie.split('; ').find((entry) => entry.startsWith('XSRF-TOKEN='))?.split('=')[1] ?? ''
      const response = await fetch(`/api${url}`, { method: verb as string, headers: { 'Content-Type': 'application/json', 'X-XSRF-TOKEN': token }, ...(json ? { body: json as string } : {}) })
      return response.json()
    },
    [method, path, body === undefined ? undefined : JSON.stringify(body)],
  )

/** Puts an activity in the third place of the week and opens it. The clock is under the control of the test. */
async function openActivity(page: Page, activityId: string): Promise<string> {
  await page.clock.install()
  await open(page, 'home')
  const week = (await api(page, 'GET', '/plan/week')) as { slots: { id: string }[] }
  const slotId = week.slots[2]!.id
  await api(page, 'POST', `/plan/slots/${slotId}/swap`, { activityId })
  await page.goto(`/plan/${slotId}/session`)
  // Not just the heading, which is there while the activity loads: a test that stops the clock then would stop the loading.
  await expect(page.getByRole('button', { name: /^Start/ })).toBeVisible()
  return slotId
}
/** What someone gets who pastes into another app. Reading the clipboard directly needs a permission that only Chromium knows. */
async function pasted(page: Page): Promise<string> {
  const other = await page.context().newPage()
  await other.setContent('<textarea autofocus></textarea>')
  await other.getByRole('textbox').press('ControlOrMeta+V')
  const text = await other.getByRole('textbox').inputValue()
  await other.close()
  return text
}
const completion = (page: Page) => page.waitForRequest((request) => request.url().endsWith('/complete'))
const sent = (request: Request) => request.postDataJSON() as Record<string, unknown>

// A route that is still answering when a test ends would fail that test.
test.afterEach(({ page }) => page.unrouteAll({ behavior: 'ignoreErrors' }))

test('swap: pick another activity, or keep things as they are', async ({ page }) => {
  await open(page, 'home', '/plan')
  await page.getByRole('link', { name: 'Swap Breathing meditation' }).click()
  await expect(page.getByText('instead of Breathing meditation')).toBeVisible()
  await expectGoodScreen(page)
  await page.getByRole('link', { name: 'Keep things as they are' }).click()
  await page.getByRole('link', { name: 'Swap Breathing meditation' }).click()
  await page.getByRole('button', { name: 'Choose Cyclic sighing' }).click()
  await expect(page).toHaveURL('/plan')
  await expect(page.getByRole('status')).toContainText('Cyclic sighing is now part of your week.')
  await expect(page.getByRole('heading', { name: 'Cyclic sighing' })).toBeVisible()
  await page.goBack()
  await expect(page).not.toHaveURL(/swap/)
})

test('skip: asks first, then takes it off the list without a word of blame', async ({ page }) => {
  await open(page, 'home', '/plan')
  await page.getByRole('button', { name: 'Skip Breathing meditation' }).click()
  await expect(page.getByRole('button', { name: 'Keep it' })).toBeFocused()
  await page.keyboard.press('Escape')
  await expect(page.getByRole('dialog')).toHaveCount(0)
  await page.getByRole('button', { name: 'Skip Breathing meditation' }).click()
  await page.getByRole('button', { name: 'Skip it' }).click()
  await expect(page.getByRole('status')).toContainText('That’s fine.')
  await expect(page.getByText('Skipped', { exact: true })).toBeVisible()
  await expect(page.getByRole('heading', { name: '1 of 3 this week' })).toBeVisible()
  await expectGoodScreen(page)
})

test('an activity that is gone says so and leads back', async ({ page }) => {
  await open(page, 'home', '/plan/gone/session')
  await expect(page.getByRole('alert')).toContainText('no longer here')
  await page.getByRole('link', { name: 'Back to this week' }).click()
  await expect(page).toHaveURL('/plan')
})

test('guided: steps move on by themselves and by hand, then it is saved and rated', async ({ page }) => {
  await openActivity(page, 'CAL-01')
  const started = page.waitForRequest('**/api/events')
  await page.getByRole('button', { name: 'Start' }).click()
  expect(sent(await started)).toMatchObject({ events: [{ name: 'activity_started', properties: { activity_id: 'CAL-01' } }] })
  await expect(page.getByRole('heading', { level: 1, name: 'Breathing meditation' })).toBeFocused()
  await expect(page.getByText('Step 1 of 3')).toBeVisible()
  await expectGoodScreen(page)
  await expectFitsNarrowPhone(page)
  await page.clock.fastForward(201_000)
  await expect(page.getByText('Step 2 of 3')).toBeVisible()
  await page.getByRole('button', { name: 'Next' }).click()
  await expect(page.getByText('Step 3 of 3')).toBeVisible()
  await page.getByRole('button', { name: 'Back' }).click()
  await expect(page.getByText('Step 2 of 3')).toBeVisible()
  const request = completion(page)
  await page.clock.fastForward(401_000)
  const body = sent(await request)
  expect(body).toMatchObject({ stoppedEarly: false })
  expect(body.durationSeconds).toBeGreaterThan(590)
  await expect(page.getByRole('heading', { level: 1, name: 'All done' })).toBeFocused()
  await expect(page.getByRole('heading', { name: '2 of 3 this week' })).toBeVisible()
  await page.getByRole('radio', { name: '4' }).check({ force: true })
  await expect(page.getByText('Thanks, that’s saved.')).toBeVisible()
  await expectGoodScreen(page)
  await expectFitsNarrowPhone(page)
  await page.getByRole('button', { name: 'Back to this week' }).click()
  await expect(page.getByText('Rated 4 of 5')).toHaveCount(2)
})

test('guided: every press of Next counts, however quick', async ({ page }) => {
  await openActivity(page, 'CAL-01')
  await page.getByRole('button', { name: 'Start' }).click()
  await freezeClock(page)
  await page.getByRole('button', { name: 'Next' }).click()
  await expect(page.getByText('Step 2 of 3')).toBeVisible()
  await page.getByRole('button', { name: 'Next' }).click()
  await expect(page.getByText('Step 3 of 3')).toBeVisible()
  const request = completion(page)
  await page.getByRole('button', { name: 'Finish' }).click()
  expect(sent(await request)).toMatchObject({ stoppedEarly: false })
})

test('a result that can’t be saved is kept, and sent again with the same ID', async ({ page }) => {
  await openActivity(page, 'CAL-12')
  await page.getByRole('button', { name: 'Start reading' }).click()
  await page.route('**/complete', (route) => route.abort())
  const first = completion(page)
  await page.getByRole('button', { name: 'I’ve read this' }).click()
  await expect(page.getByRole('alert')).toContainText('isn’t saved yet')
  await page.unroute('**/complete')
  const second = completion(page)
  await page.getByRole('button', { name: 'Try again' }).press('Enter')
  expect(sent(await second)).toEqual(sent(await first))
  await expect(page.getByRole('heading', { level: 1 })).toBeFocused()
  await expect(page.getByRole('heading', { name: '2 of 3 this week' })).toBeVisible()
})

test('a result that can’t be saved also counts for someone who leaves', async ({ page }) => {
  await openActivity(page, 'CAL-12')
  await page.getByRole('button', { name: 'Start reading' }).click()
  await page.route('**/complete', (route) => route.abort(), { times: 1 })
  await page.getByRole('button', { name: 'I’ve read this' }).click()
  await expect(page.getByRole('alert')).toContainText('saves it on your next visit')
  await expectGoodScreen(page)
  const again = completion(page)
  await page.getByRole('link', { name: 'Alice' }).first().click()
  expect(sent(await again)).toMatchObject({ activityId: 'CAL-12', finishedAt: expect.any(String) })
  await expect(page.getByRole('region', { name: '2 of 3 this week' })).toBeVisible()
  expect(await page.evaluate(() => localStorage.getItem('alice.finished-activities'))).toBeNull()
})

test('only an activity that counts for this week is called one more for it', async ({ page }) => {
  const slotId = await openActivity(page, 'CAL-12')
  const read = async () => {
    await page.getByRole('button', { name: 'Start reading' }).click()
    await page.getByRole('button', { name: 'I’ve read this' }).click()
  }
  await read()
  await expect(page.getByRole('heading', { name: '2 of 3 this week' })).toBeVisible()
  await expect(page.getByText('That’s one more for this week.')).toBeVisible()
  await page.goto(`/plan/${slotId}/session`)
  await read()
  await expect(page.getByRole('heading', { name: '2 of 3 this week' })).toBeVisible()
  await expect(page.getByText('Nicely done.', { exact: true })).toBeVisible()
})

test('breathing: says what to do in words, and ends after a whole round', async ({ page }) => {
  await openActivity(page, 'CAL-05')
  await freezeClock(page)
  await page.getByRole('button', { name: 'Start' }).click()
  const voice = page.getByRole('status')
  await expect(voice).toHaveText('Breathe in')
  await page.clock.runFor(3200)
  await expect(voice).toHaveText('And a little more')
  await page.clock.runFor(1000)
  await expect(voice).toHaveText('Long breath out')
  const request = completion(page)
  await page.clock.fastForward(295_000)
  await expect(page.getByRole('timer')).toHaveText('0:01 left')
  await page.clock.runFor(1000)
  expect(sent(await request).durationSeconds).toBe(300)
})

test('breathing: the sun moves with the breath, and stands still with reduced motion', async ({ page }) => {
  const level = () => page.locator('.breath-sun').evaluate((sun) => Number(getComputedStyle(sun).getPropertyValue('--level')))
  await openActivity(page, 'CAL-05')
  await freezeClock(page)
  await page.getByRole('button', { name: 'Start' }).click()
  await page.clock.runFor(3900)
  expect(await level()).toBeGreaterThan(0.9)
  await page.clock.runFor(5000)
  expect(await level()).toBeLessThan(0.2)

  await page.emulateMedia({ reducedMotion: 'reduce' })
  await page.clock.resume()
  await page.reload()
  await expect(page.getByRole('button', { name: 'Start' })).toBeVisible()
  await freezeClock(page)
  await page.getByRole('button', { name: 'Start' }).click()
  const before = await level()
  await page.clock.runFor(3900)
  expect(await level()).toBe(before)
  await expect(page.locator('.rhythm-now')).toHaveText(/And a little more/)
  await page.clock.resume()
  await expectGoodScreen(page)
  await expectFitsNarrowPhone(page)
})

test('a walk counts up without a target and asks for the minutes', async ({ page }) => {
  await openActivity(page, 'MOV-05')
  await page.getByRole('button', { name: 'Start' }).click()
  await page.clock.fastForward(12 * 60_000)
  // Someone who looks at help during a walk is still walking.
  await page.getByRole('link', { name: 'I need more help' }).click()
  await page.clock.fastForward(60_000)
  await page.getByRole('button', { name: 'Close' }).click()
  await expect(page.getByRole('timer')).toContainText('13:0')
  await page.getByRole('button', { name: 'I’m back' }).click()
  const minutes = page.getByLabel('How many minutes did you walk?')
  await expect(minutes).toHaveValue('13')
  await minutes.fill('a while')
  await page.getByRole('button', { name: 'Save' }).click()
  await expect(minutes).toHaveAccessibleDescription(/Enter whole minutes/)
  await expectGoodScreen(page)
  await minutes.fill('20')
  const request = completion(page)
  await page.keyboard.press('Enter')
  expect(sent(await request)).toMatchObject({ minutesWalked: 20, durationSeconds: 1200, stoppedEarly: false })
})

test('an activity that wasn’t rated at the end can be rated later', async ({ page }) => {
  await openActivity(page, 'CAL-12')
  await page.getByRole('button', { name: 'Start reading' }).click()
  await page.getByRole('button', { name: 'I’ve read this' }).click()
  await page.getByRole('button', { name: 'Back to this week' }).click()
  await page.getByRole('button', { name: /^Say how it was/ }).click()
  await page.route('**/rating', (route) => route.abort())
  await page.getByRole('radio', { name: '2' }).check({ force: true }).catch(() => undefined)
  await expect(page.getByRole('alert')).toContainText('wasn’t saved')
  await page.unroute('**/rating')
  await page.getByRole('radio', { name: '2' }).check({ force: true })
  await expect(page.getByText('Rated 2 of 5')).toBeVisible()
})

test('something done away from the screen can be noted afterwards', async ({ page }) => {
  await openActivity(page, 'CAL-07')
  await page.getByRole('button', { name: 'I’ve already done it' }).click()
  await page.getByLabel('About how many minutes was it?').fill('15')
  const request = completion(page)
  await page.getByRole('button', { name: 'Save' }).click()
  expect(sent(await request)).toMatchObject({ durationSeconds: 900 })
  expect(sent(await request)).not.toHaveProperty('minutesWalked')
})

test('stop: pauses first, and closing it carries on where it was', async ({ page }) => {
  await openActivity(page, 'CAL-01')
  await page.getByRole('button', { name: 'Start' }).click()
  await page.clock.fastForward(60_000)
  await page.getByRole('button', { name: 'Pause or stop' }).click()
  await expect(page.getByRole('dialog', { name: 'Paused' })).toBeVisible()
  await page.clock.fastForward(300_000)
  // More help is one press away, and the pause is still there afterwards.
  await page.getByRole('link', { name: /^Talk to someone/ }).click()
  await expect(page.getByRole('link', { name: 'Call 999' })).toBeVisible()
  await page.getByRole('button', { name: 'Close' }).click()
  await page.getByRole('button', { name: 'Carry on' }).click()
  await expect(page.getByRole('timer')).toContainText(/^(9:0|8:5)/)
})

test('stop: ending notes it as stopped early and keeps the activity in the week', async ({ page }) => {
  await openActivity(page, 'CAL-01')
  await page.getByRole('button', { name: 'Start' }).click()
  await page.clock.fastForward(30_000)
  await page.getByRole('button', { name: 'Pause or stop' }).click()
  const request = completion(page)
  await page.getByRole('button', { name: 'End here' }).click()
  expect(sent(await request)).toMatchObject({ stoppedEarly: true })
  await expect(page.getByRole('heading', { name: 'That’s fine for today' })).toBeFocused()
  await expectGoodScreen(page)
  await page.getByRole('link', { name: 'Back to this week' }).click()
  await expect(page.getByRole('link', { name: 'Open Breathing meditation' })).toBeVisible()
})

for (const [button, heading] of [['Just walk instead', 'Just walk'], ['A breathing timer instead', 'Box breathing']] as const) {
  test(`stop: "${button}" starts from zero`, async ({ page }) => {
    await openActivity(page, 'CAL-01')
    await page.getByRole('button', { name: 'Start' }).click()
    await page.clock.fastForward(90_000)
    await page.getByRole('button', { name: 'Pause or stop' }).click()
    const request = completion(page)
    await page.getByRole('button', { name: new RegExp(`^${button}`) }).click()
    expect(sent(await request)).toMatchObject({ stoppedEarly: true })
    await expect(page.getByRole('heading', { level: 1, name: heading })).toBeFocused()
    await expect(page.getByRole('timer')).toContainText(button.startsWith('Just') ? '0:0' : '3:1')
    await expectGoodScreen(page)
    await page.getByRole('button', { name: 'Pause or stop' }).click()
    await page.getByRole('button', { name: 'End here' }).click()
    await expect(page.getByRole('heading', { name: 'That’s fine for today' })).toBeVisible()
  })
}

test('journal: the words never leave the page unless the user takes them', async ({ page, context }) => {
  const words = 'A very private thought'
  const bodies: string[] = []
  page.on('request', (request) => bodies.push(request.postData() ?? ''))
  await openActivity(page, 'CAL-09')
  await page.getByRole('button', { name: 'Start writing' }).click()
  await page.getByRole('textbox').first().fill(words)
  await expectGoodScreen(page)
  await expectFitsNarrowPhone(page)

  // Help opens on top without asking, and the words are still there.
  await page.getByRole('link', { name: 'I need more help' }).click()
  await page.getByRole('button', { name: 'Close' }).click()
  await expect(page.getByRole('textbox').first()).toHaveValue(words)

  // Leaving asks first.
  await page.getByRole('link', { name: 'Alice' }).click()
  await expect(page.getByRole('dialog', { name: 'Leave without your words?' })).toBeVisible()
  await page.getByRole('button', { name: 'Stay here' }).click()

  await page.getByRole('button', { name: 'I’ve finished writing' }).click()
  await expect(page.getByRole('heading', { name: 'All done' })).toBeVisible()
  await page.getByRole('button', { name: 'Back to this week' }).click()
  await expect(page.getByRole('dialog', { name: 'Leave without your words?' })).toBeVisible()
  await page.getByRole('button', { name: 'Stay here' }).click()

  const file = page.waitForEvent('download')
  await page.getByRole('button', { name: 'Download' }).click()
  expect((await file).suggestedFilename()).toBe('gratitude-journalling.txt')
  await page.getByRole('button', { name: 'Back to this week' }).click()
  await expect(page).toHaveURL('/plan')

  expect(bodies.filter((body) => body.includes(words))).toEqual([])
  const { origins } = await context.storageState({ indexedDB: true })
  expect(JSON.stringify(origins)).not.toContain(words)
})

test('journal: copying keeps the words, and leaving with them asks once', async ({ page }) => {
  await openActivity(page, 'CAL-09')
  await page.getByRole('button', { name: 'Start writing' }).click()
  await page.getByRole('textbox').first().fill('Tea with Sam')
  await page.getByRole('button', { name: 'Copy' }).click()
  await expect(page.getByRole('status')).toContainText('Copied')
  expect(await pasted(page)).toContain('Tea with Sam')
  // Changed since: it asks again.
  await page.getByRole('textbox').first().fill('Tea with Sam and Jo')
  await page.getByRole('link', { name: 'Alice' }).click()
  await page.getByRole('button', { name: 'Leave' }).click()
  await expect(page.getByRole('dialog')).toHaveCount(0)
  await expect(page).toHaveURL('/')
})

test('journal: the session ending elsewhere asks before the words go', async ({ page }) => {
  await openActivity(page, 'CAL-09')
  await page.getByRole('button', { name: 'Start writing' }).click()
  await page.getByRole('textbox').first().fill('Tea with Sam')
  await page.context().clearCookies({ name: 'MOCK' })
  await page.getByRole('button', { name: 'I’ve finished writing' }).click()
  await expect(page.getByRole('dialog', { name: 'Leave without your words?' })).toBeVisible()
  await page.getByRole('button', { name: 'Stay here' }).click()
  await page.getByRole('button', { name: 'Copy' }).click()
  await expect(page.getByText('Copied.')).toBeVisible()
  expect(await pasted(page)).toContain('Tea with Sam')
  await page.getByRole('link', { name: 'Alice' }).click()
  await expect(page).toHaveURL('/welcome')
})

test('journal: closing the tab or reloading asks as well', async ({ page }) => {
  await openActivity(page, 'CAL-09')
  await page.getByRole('button', { name: 'Start writing' }).click()
  await page.getByRole('textbox').first().fill('Tea with Sam')
  const asked = page.waitForEvent('dialog')
  const reload = page.reload()
  const dialog = await asked
  expect(dialog.type()).toBe('beforeunload')
  await dialog.accept()
  await reload
  await expect(page.getByRole('button', { name: 'Start writing' })).toBeVisible()
})

test('two quick ratings: the last one stays, however slow the first is', async ({ page }) => {
  await open(page, 'home', '/plan')
  await page.getByRole('link', { name: /^Do it again/ }).click()
  await page.getByRole('button', { name: 'I’ve already done it' }).click()
  await page.getByLabel('How many minutes').fill('5')
  await page.keyboard.press('Enter')
  await page.route('**/rating', async (route) => {
    if (route.request().postDataJSON().rating === 2) await new Promise((done) => setTimeout(done, 700))
    await route.continue()
  })
  await page.getByRole('radio', { name: '2' }).check({ force: true })
  await page.getByRole('radio', { name: '5' }).check({ force: true })
  await page.waitForTimeout(1500)
  await page.goto('/plan')
  await expect(page.getByText('Rated 5 of 5')).toBeVisible()
})

test('skip: focus goes to what happened, because the button is gone', async ({ page }) => {
  await open(page, 'home', '/plan')
  await page.getByRole('button', { name: 'Skip Breathing meditation' }).click()
  await page.getByRole('button', { name: 'Skip it' }).click()
  await expect(page.getByText('Skipped', { exact: true })).toBeVisible()
  await expect(page.locator(':focus')).toContainText('That’s fine.')
})

test('rating later by keyboard: focus goes to the first choice', async ({ page }) => {
  await open(page, 'home', '/plan')
  await page.getByRole('link', { name: 'Open Breathing meditation' }).click()
  await page.getByRole('button', { name: 'Start' }).click()
  for (const name of ['Next', 'Next', 'Finish']) await page.getByRole('button', { name }).click()
  await page.getByRole('button', { name: 'Back to this week' }).click()
  await page.getByRole('button', { name: /^Say how it was/ }).focus()
  await page.keyboard.press('Enter')
  await expect(page.getByRole('group', { name: 'How was it for you?' })).toBeVisible()
  await expect(page.getByRole('radio', { name: '1' })).toBeFocused()
})

test('a first plan that runs for longer says when the next week really starts', async ({ page }) => {
  await page.route('**/api/plan/week', async (route) => {
    const response = await route.fetch()
    await route.fulfill({ response, json: { ...(await response.json()), weekStart: '2026-01-02', weekEnd: '2026-01-11' } })
  })
  await open(page, 'home', '/plan')
  await expect(page.getByText('Monday 12 January')).toBeVisible()
})

test('skip: an activity that changed in another window says so and loads the week again', async ({ page }) => {
  await open(page, 'home', '/plan')
  await page.route('**/skip', (route) => route.fulfill({ status: 409, contentType: 'application/problem+json', body: JSON.stringify({ status: 409, code: 'already_done' }) }))
  await page.getByRole('button', { name: 'Skip Breathing meditation' }).click()
  const week = page.waitForRequest('**/api/plan/week')
  await page.getByRole('button', { name: 'Skip it' }).click()
  await expect(page.getByRole('alert')).toContainText('changed in the meantime')
  await week
})

test('a skipped activity can be done after all', async ({ page }) => {
  await open(page, 'home', '/plan')
  await page.getByRole('button', { name: 'Skip Breathing meditation' }).click()
  await page.getByRole('button', { name: 'Skip it' }).click()
  await page.getByRole('link', { name: /^Do it after all/ }).click()
  await page.getByRole('button', { name: 'Start' }).click()
  for (const name of ['Next', 'Next', 'Finish']) await page.getByRole('button', { name }).click()
  await expect(page.getByRole('heading', { name: '2 of 3 this week' })).toBeVisible()
})

test('rating later fits in one line on the narrowest phone', async ({ page }) => {
  await open(page, 'home', '/plan')
  await page.route('**/api/plan/week', async (route) => {
    const response = await route.fetch()
    const week = await response.json()
    await route.fulfill({ response, json: { ...week, slots: week.slots.map((slot: object) => ({ ...slot, rating: null })) } })
  })
  await page.reload()
  await page.getByRole('button', { name: /^Say how it was/ }).click()
  await expectFitsNarrowPhone(page)
  const choices = await page.locator('.rating .choice').evaluateAll((all) => all.map((one) => one.getBoundingClientRect()).map(({ top, width }) => ({ top, width })))
  expect(new Set(choices.map(({ top }) => top)).size).toBe(1)
  expect(Math.min(...choices.map(({ width }) => width))).toBeGreaterThanOrEqual(24)
})

for (const [id, name, length] of [['CAL-05', 'breathing', 300], ['CAL-01', 'guided', 600]] as const) {
  test(`${name}: hours asleep in a pocket don’t count`, async ({ page }) => {
    await openActivity(page, id)
    await freezeClock(page)
    await page.getByRole('button', { name: 'Start' }).click()
    const request = completion(page)
    await page.clock.fastForward(2 * 3600_000)
    expect(sent(await request).durationSeconds).toBe(length)
  })
}

test('closing a question gives the focus back to the button that asked it', async ({ page }) => {
  await open(page, 'home', '/plan')
  await page.getByRole('button', { name: 'Skip Breathing meditation' }).click()
  await page.getByRole('button', { name: 'Keep it' }).click()
  await expect(page.getByRole('button', { name: 'Skip Breathing meditation' })).toBeFocused()

  await page.getByRole('link', { name: 'Open Breathing meditation' }).click()
  await page.getByRole('button', { name: 'Start' }).click()
  await page.getByRole('button', { name: 'Pause or stop' }).click()
  await page.getByRole('link', { name: 'Talk to someone' }).click()
  await page.getByRole('button', { name: 'Close' }).click()
  await page.getByRole('button', { name: 'Carry on' }).click()
  await expect(page.getByRole('button', { name: 'Pause or stop' })).toBeFocused()
})

/** As in Safari, where a click gives a button or a link no focus. */
const withoutFocusByClick = (page: Page) => page.addInitScript(() => addEventListener('mousedown', (event) => event.preventDefault(), true))

test('closing a question or help gives the focus back in Safari too', async ({ page }) => {
  await withoutFocusByClick(page)
  await open(page, 'home', '/plan')
  await page.getByRole('button', { name: 'Skip Breathing meditation' }).click()
  await page.getByRole('button', { name: 'Keep it' }).click()
  await expect(page.getByRole('button', { name: 'Skip Breathing meditation' })).toBeFocused()
  await page.getByRole('link', { name: 'I need more help' }).click()
  await page.getByRole('button', { name: 'Close' }).click()
  await expect(page.getByRole('link', { name: 'I need more help' })).toBeFocused()
})

test('a button that was tapped has the focus in Safari too, but no ring around it', async ({ page }) => {
  await withoutFocusByClick(page)
  await open(page, 'home', '/sos')
  await page.getByRole('button', { name: /^Start/ }).click()
  await page.getByRole('button', { name: 'Pause' }).click()
  const button = page.getByRole('button', { name: 'Carry on' })
  await expect(button).toBeFocused()
  expect(await button.evaluate((element) => element.matches(':focus-visible'))).toBe(false)
  await page.keyboard.press('Tab')
  expect(await page.getByRole('button', { name: 'Stop here' }).evaluate((element) => element.matches(':focus-visible'))).toBe(true)
})
