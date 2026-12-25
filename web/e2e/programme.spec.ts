import { expect, type Page, test } from '@playwright/test'
import { expectFitsNarrowPhone, expectGoodDialog, expectGoodScreen, open } from './support.ts'

/** Words that would turn a break into a failure. */
const harsh = /fail|missed|behind|overdue|late\b|streak|incomplete/i

/** Reads the short text that is the first activity of many sessions in the mock. */
const read = async (page: Page) => {
  await page.getByRole('button', { name: 'Start reading' }).click()
  await page.getByRole('button', { name: 'I’ve read this' }).click()
}
const write = async (page: Page) => {
  await page.getByRole('button', { name: 'Start writing' }).click()
  await page.getByRole('button', { name: 'I’ve finished writing' }).click()
}

test('shows where you are, what is next, and every week, without a harsh word', async ({ page }) => {
  await open(page, 'calm', '/programme')
  await expect(page.getByRole('heading', { level: 1, name: 'Calm Programme' })).toBeVisible()
  await expect(page.getByText('Week 2 of 8, 1 of 5 sessions done')).toBeVisible()
  await expect(page.getByRole('link', { name: 'Sitting with the breath', exact: true })).toBeVisible()
  await expect(page.getByText('Opens after week 2')).toBeVisible()
  // What comes later can be seen, but not opened.
  await page.getByText('Being present in the body').click()
  await expect(page.getByText('Mindful movement', { exact: true })).toBeVisible()
  await expect(page.getByRole('link', { name: 'Mindful movement', exact: true })).toHaveCount(0)
  expect(await page.getByRole('main').innerText()).not.toMatch(harsh)
})

test('changes the pace, pauses and carries on', async ({ page }) => {
  await open(page, 'calm', '/programme')
  await page.getByRole('group', { name: 'Sessions a week' }).getByRole('radio', { name: '3' }).check()
  await expect(page.getByText('Saved. What you’ve done stays.')).toBeVisible()
  await expect(page.getByRole('radio', { name: '3' })).toBeChecked()
  await expect(page.getByText('Week 2 of 8, 1 of 3 sessions done')).toBeVisible()

  await page.getByRole('button', { name: 'Pause' }).click()
  await expect(page.getByRole('heading', { name: 'Paused for now' })).toBeVisible()
  await expect(page.getByRole('link', { name: 'Sitting with the breath', exact: true })).toHaveCount(0)
  await expectGoodScreen(page)
  await page.goto('/programme/sessions/W2-S2')
  await expect(page.getByText('The programme is paused.')).toBeVisible()
  await page.getByRole('link', { name: 'Back to the programme' }).click()
  await page.getByRole('button', { name: 'Carry on with week 2' }).click()
  await expect(page.getByRole('link', { name: 'Open “Sitting with the breath”' })).toBeVisible()
})

test('a new pace stays chosen while it is being saved, without jumping back for a moment', async ({ page }) => {
  // Notes every choice that the app itself makes, however short.
  await page.addInitScript(() => {
    const checked = Object.getOwnPropertyDescriptor(HTMLInputElement.prototype, 'checked')!
    Object.defineProperty(HTMLInputElement.prototype, 'checked', {
      ...checked,
      set(this: HTMLInputElement, on: boolean) {
        if (on && !checked.get!.call(this)) document.documentElement.dataset.choices += this.value
        checked.set!.call(this, on)
      },
    })
  })
  await open(page, 'calm', '/programme')
  const pace = page.getByRole('group', { name: 'Sessions a week' })
  await expect(pace.getByRole('radio', { name: '5' })).toBeChecked()
  for (const value of ['3', '4', '5', '3', '4', '5', '3', '4']) {
    await page.evaluate(() => void (document.documentElement.dataset.choices = ''))
    await pace.getByRole('radio', { name: value }).click()
    await expect(page.getByText(`1 of ${value} sessions done`).first()).toBeVisible()
    expect((await page.locator('html').getAttribute('data-choices'))?.replaceAll(value, '')).toBe('')
  }
})

test('of two quick changes of pace, the last one stays', async ({ page }) => {
  await open(page, 'calm', '/programme')
  let sent = 0
  await page.route('**/api/programmes/calm', async (route) => {
    // The first one is slow on its way. The second must wait for it.
    if (++sent === 1) await new Promise((resolve) => setTimeout(resolve, 500))
    await route.fallback()
  })
  const pace = page.getByRole('group', { name: 'Sessions a week' })
  await pace.getByRole('radio', { name: '4' }).click()
  await pace.getByRole('radio', { name: '3' }).click()
  await expect(page.getByText('Saved. What you’ve done stays.')).toBeVisible()
  expect(sent).toBe(2)
  await page.reload()
  await expect(pace.getByRole('radio', { name: '3' })).toBeChecked()
})

test('a pace that wasn’t saved goes back to the one that counts', async ({ page }) => {
  await open(page, 'calm', '/programme')
  await page.route('**/api/programmes/calm', (route) => route.fulfill({ status: 500 }))
  const pace = page.getByRole('group', { name: 'Sessions a week' })
  await pace.getByRole('radio', { name: '3' }).click()
  await expect(page.getByRole('alert')).toContainText('Try again')
  await expect(pace.getByRole('radio', { name: '5' })).toBeChecked()
})

test('keeps the place of someone who goes without a plan', async ({ page }) => {
  await open(page, 'calm', '/settings/plan')
  await page.getByRole('radio', { name: 'No plan for now' }).check()
  await page.getByRole('button', { name: 'Save plan' }).click()
  await expect(page.getByText('Saved.')).toBeVisible()
  await page.goto('/programme')
  await expect(page.getByText('You’re going without a plan at the moment.')).toBeVisible()
  await expect(page.getByRole('button', { name: 'Go back to the programme' })).toBeVisible()
})

test('steps down to a flexible week and finds the place again', async ({ page }) => {
  await open(page, 'calm', '/programme')
  await page.getByRole('button', { name: 'Change to a flexible week' }).click()
  await expectGoodDialog(page)
  await expect(page.getByRole('button', { name: 'Stay with the programme' })).toBeFocused()
  await page.getByRole('dialog').getByRole('button', { name: 'Change to a flexible week' }).click()
  await expect(page).toHaveURL('/plan')
  await expect(page.getByText('Your place in the programme is kept.')).toBeVisible()
  await page.getByRole('link', { name: 'Settings' }).click()
  await page.getByRole('link', { name: 'Your programme' }).click()
  await page.getByRole('button', { name: 'Go back to the programme' }).click()
  await expect(page.getByText('Week 2 of 8, 1 of 5 sessions done')).toBeVisible()
})

test('plays a session of two parts, saves it once with its rating, and opens the next', async ({ page }) => {
  await open(page, 'calm', '/programme')
  await page.getByRole('link', { name: 'Open “Sitting with the breath”' }).click()
  await expect(page.getByText('Week 2: Sitting with the breath, part 1 of 2')).toBeVisible()
  await expectGoodScreen(page)
  await read(page)
  await expect(page.getByText('part 2 of 2')).toBeVisible()
  await expect(page.getByRole('heading', { level: 1, name: 'Breathing meditation' })).toBeFocused()
  await page.clock.install()
  await page.getByRole('button', { name: 'Start' }).click()
  // Minute by minute. Drawing every single moment takes a slow computer longer than a test may last.
  for (let minute = 0; minute < 11; minute++) await page.clock.fastForward(60_000)
  await expect(page.getByRole('heading', { level: 1, name: 'All done' })).toBeVisible()
  await expectGoodScreen(page)
  await page.getByRole('group', { name: 'How was it for you?' }).getByRole('radio', { name: '4' }).check()
  const sent = page.waitForRequest('**/api/programmes/sessions/W2-S2/complete')
  await page.getByRole('button', { name: 'Finish' }).click()
  const body = (await sent).postDataJSON() as { rating: number; durationSeconds: number }
  expect(body.rating).toBe(4)
  expect(body.durationSeconds).toBeGreaterThanOrEqual(600)
  await page.getByRole('link', { name: 'Back to the programme' }).click()
  await expect(page.getByRole('link', { name: 'Open “Noticing pleasant moments”' })).toBeVisible()
})

test('a session that was finished counts even if nobody presses the last button', async ({ page }) => {
  await open(page, 'calm-week-4', '/programme/sessions/W4-S1')
  await read(page)
  await expect(page.getByRole('heading', { level: 1, name: 'All done' })).toBeVisible()
  const sent = page.waitForRequest('**/api/programmes/sessions/W4-S1/complete')
  await page.getByRole('link', { name: 'Alice' }).first().click()
  expect((await sent).postDataJSON()).not.toHaveProperty('rating')
  await page.goto('/programme')
  await expect(page.getByText('1 of 5 sessions done').first()).toBeVisible()
})

test('says so when saving a session didn’t work, and tries again with the same ID', async ({ page }) => {
  const ids: string[] = []
  await open(page, 'calm-week-4', '/programme/sessions/W4-S1')
  await page.route('**/api/programmes/sessions/*/complete', (route) => {
    ids.push((route.request().postDataJSON() as { completionId: string }).completionId)
    return ids.length === 1 ? route.fulfill({ status: 500 }) : route.fallback()
  })
  await read(page)
  await page.getByRole('button', { name: 'Finish' }).click()
  await expect(page.getByRole('alert')).toContainText('isn’t saved yet')
  await page.getByRole('button', { name: 'Finish' }).click()
  await expect(page.getByText('Saved. That’s one more session done.')).toBeVisible()
  expect(new Set(ids).size).toBe(1)
})

test('after a failed save, leaving the screen sends the session and its rating once more', async ({ page }) => {
  const bodies: unknown[] = []
  await open(page, 'calm-week-4', '/programme/sessions/W4-S1')
  await page.route('**/api/programmes/sessions/*/complete', (route) => {
    bodies.push(route.request().postDataJSON())
    return bodies.length === 1 ? route.fulfill({ status: 500 }) : route.fallback()
  })
  await read(page)
  await page.getByRole('radio', { name: '4' }).check()
  await page.getByRole('button', { name: 'Finish' }).click()
  await expect(page.getByRole('alert')).toBeVisible()
  await page.getByRole('link', { name: 'Alice' }).first().click()
  await expect.poll(() => bodies.length).toBe(2)
  expect(bodies[1]).toEqual(bodies[0])
})

test('a page left open for days still counts as one session of at most a day', async ({ page }) => {
  await page.clock.install()
  await open(page, 'calm-week-4', '/programme/sessions/W4-S1')
  await page.getByRole('button', { name: 'Start reading' }).click()
  await page.clock.fastForward('30:00:00')
  await page.getByRole('button', { name: 'I’ve read this' }).click()
  const sent = page.waitForRequest('**/complete')
  await page.getByRole('button', { name: 'Finish' }).click()
  expect((await sent).postDataJSON()).toHaveProperty('durationSeconds', 86_400)
})

test('week 4 leads on to its questionnaires, or leaves them for later', async ({ page }) => {
  await open(page, 'calm-week-4', '/programme/sessions/W4-S1')
  await read(page)
  await page.getByRole('button', { name: 'Finish' }).click()
  await expect(page.getByRole('heading', { name: 'A few questions to go with it' })).toBeVisible()
  await expect(page.getByText('asks 36 questions again')).toBeVisible()
  await expectGoodScreen(page)
  await page.getByRole('link', { name: 'Answer them now' }).click()
  await expect(page).toHaveURL('/questionnaires')
})

test('the last week ends the programme with its questionnaires and a choice of what comes next', async ({ page }) => {
  await open(page, 'calm-last', '/programme/sessions/W8-S3')
  await write(page)
  await page.getByRole('button', { name: 'Finish' }).click()
  await expect(page.getByText('That was the last session of the programme.')).toBeVisible()
  await expect(page.getByRole('heading', { level: 1, name: 'All done' })).toBeFocused()
  await expect(page.getByText('asks 78 questions again')).toBeVisible()
  await page.getByRole('link', { name: 'Later' }).click()
  await expect(page.getByRole('heading', { name: 'You’ve come to the end of the eight weeks' })).toBeVisible()
  await expectGoodScreen(page)
  // Doing it once more is one more session, and not the end a second time.
  await page.getByText('Keeping it going').click()
  await page.getByRole('link', { name: 'Looking back, planning ahead' }).click()
  await write(page)
  await page.getByRole('button', { name: 'Finish' }).click()
  await expect(page.getByText('Saved. That’s one more session done.')).toBeVisible()
  await page.goto('/programme')
  await page.getByRole('button', { name: 'Go on with a flexible week' }).click()
  await expect(page).toHaveURL('/plan')
  await page.goto('/programme')
  await page.getByRole('button', { name: 'Start it again' }).click()
  await expect(page.getByText('Week 1 of 8, 0 of 5 sessions done')).toBeVisible()
})

test('a session with a choice asks first', async ({ page }) => {
  await open(page, 'calm', '/programme/sessions/W1-S4')
  await page.getByRole('button', { name: 'Continue' }).click()
  await expect(page.getByText('Choose one to go on.')).toBeVisible()
  await page.getByRole('radio', { name: 'Gratitude journalling' }).check()
  await page.getByRole('button', { name: 'Continue' }).click()
  await expect(page.getByRole('heading', { level: 1, name: 'Gratitude journalling' })).toBeVisible()
  await write(page)
  const sent = page.waitForRequest('**/complete')
  await page.getByRole('button', { name: 'Finish' }).click()
  expect((await sent).postDataJSON()).toHaveProperty('activityId', 'CAL-09')
})

test('a session that isn’t open yet says so', async ({ page }) => {
  await open(page, 'calm', '/programme/sessions/W3-S1')
  await expect(page.getByText('This session isn’t open yet.')).toBeVisible()
  await expectGoodScreen(page)
  await open(page, 'calm', '/programme/sessions/nothing')
  await expect(page.getByText('This is no longer here.')).toBeVisible()
})

test('an add-on: offer, start, first rating and progress', async ({ page }) => {
  await open(page, 'add-on-offer')
  await page.getByRole('link', { name: 'Have a look' }).click()
  await page.getByRole('button', { name: 'Start these sessions' }).click()
  await expect(page.getByText('Choose one to go on.')).toBeVisible()
  await page.getByRole('radio', { name: 'Money worries' }).check()
  await page.getByRole('button', { name: 'Start these sessions' }).click()
  await expect(page.getByRole('heading', { level: 1, name: 'Money worries' })).toBeFocused()
  await page.getByRole('link', { name: 'Open “How this worry affects us”' }).click()
  const slider = page.getByRole('slider', { name: 'How much is money weighing on you' })
  await page.getByRole('button', { name: 'Continue' }).click()
  await expect(page.getByText('Move the slider, or skip this one.')).toBeVisible()
  await slider.focus()
  await page.keyboard.press('ArrowRight')
  await page.keyboard.press('ArrowRight')
  await expect(slider).toHaveValue('6')
  await page.getByRole('button', { name: 'Continue' }).click()
  await read(page)
  const sent = page.waitForRequest('**/complete')
  await page.getByRole('button', { name: 'Finish' }).click()
  expect((await sent).postDataJSON()).toHaveProperty('areaRating', 6)
  await page.getByRole('link', { name: 'Back to the programme' }).click()
  await expect(page.getByText('Week 1 of 4, 1 of 2 sessions done')).toBeVisible()
})

test('one add-on at a time: a new one says that it takes the place of a paused one', async ({ page }) => {
  await open(page, 'add-on', '/programme')
  await page.getByRole('button', { name: 'Pause' }).click()
  await expect(page.getByRole('heading', { name: 'Work and job security' })).toBeVisible()
  await expect(page.getByText('it takes the place of “Money worries”')).toBeVisible()
  // Nothing about a break to someone who is taking one.
  await expect(page.getByText('You can pause')).toHaveCount(0)
  await page.getByRole('button', { name: 'Carry on with week 2' }).click()
  await expect(page.getByRole('heading', { name: 'Work and job security' })).toHaveCount(0)
})

test('settings name both programmes', async ({ page }) => {
  await open(page, 'calm', '/programme')
  await page.getByRole('radio', { name: 'Money worries' }).check()
  await page.getByRole('button', { name: 'Start these sessions' }).click()
  await expect(page.getByRole('heading', { level: 1, name: 'Your programmes' })).toBeVisible()
  await page.getByRole('link', { name: 'Settings' }).click()
  await expect(page.getByRole('link', { name: 'Your programmes' })).toBeVisible()
  await expect(page.getByText('Calm Programme and Money worries')).toBeVisible()
})

test('no to an add-on takes the offer away', async ({ page }) => {
  await open(page, 'add-on-offer', '/programme')
  await page.getByRole('button', { name: 'No, thanks' }).click()
  await expect(page.getByText('There’s no programme for you at the moment.')).toBeVisible()
  await page.goto('/')
  await expect(page.getByRole('heading', { name: 'How is today?' })).toBeVisible()
  await expect(page.getByRole('link', { name: 'Have a look' })).toHaveCount(0)
})

test('the closing rating of an add-on leads to another offer only while the worry still weighs', async ({ page }) => {
  for (const [key, offered] of [['End', true], ['Home', false]] as const) {
    await open(page, 'add-on-last', '/programme/sessions/AO-money-W4-S2')
    const slider = page.getByRole('slider')
    await slider.focus()
    await page.keyboard.press('ArrowRight')
    await page.keyboard.press(key)
    await page.getByRole('button', { name: 'Continue' }).click()
    await write(page)
    await page.getByRole('button', { name: 'Finish' }).click()
    await expect(page.getByText('That was the last session of “Money worries”.')).toBeVisible()
    await expect(page.getByRole('heading', { name: 'Still on your mind?' })).toHaveCount(offered ? 1 : 0)
  }
})

test('the programme fits a narrow phone and says when it can’t be loaded', async ({ page }) => {
  await open(page, 'calm', '/programme')
  await page.getByText('Keeping it going').click()
  await expectFitsNarrowPhone(page)
  await page.goto('/programme?mock=calm&mock-fail=/programmes')
  await expect(page.getByRole('alert')).toContainText('Try again')
})
