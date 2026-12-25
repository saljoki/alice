import { expect, type Page, test } from '@playwright/test'
import { answerAll, answerOne, api, checkIn, joinQuickly, joinWithPlan, perceivedStress, safetyEvents, signIn, travel, travelToHour } from './time.ts'

/** The fixed words of the Safety sheet. */
const message = /^It sounds like things are hard right now\. Talking to someone can really help/
const help = (page: Page) => page.getByRole('dialog', { name: 'Help' })
const card = (page: Page) => page.getByRole('region', { name: 'Talk to someone' })
const triggers = async (page: Page, email: string) => (await safetyEvents(page, email)).map((event) => event.trigger)

/** Joins and answers everything up to the safety question. */
async function upToSafetyQuestion(page: Page): Promise<string> {
  const email = await joinQuickly(page)
  for (;;) {
    const { next } = await api<{ next: string }>(page, 'GET', '/api/assessments/due')
    if (next === 'safety_question') return email
    await answerOne(page, next)
  }
}

async function answerYes(page: Page): Promise<void> {
  await page.goto('/questionnaires/safety_question')
  await page.getByRole('radio', { name: 'Yes' }).check({ force: true })
  await page.getByRole('button', { name: 'Continue' }).click()
}

async function moveSliders(page: Page, stress: number, mood: number): Promise<void> {
  for (const [name, value] of [['Stress', stress], ['Mood', mood]] as const) {
    const slider = page.getByRole('slider', { name })
    await slider.press('Home')
    for (let step = 0; step < value; step++) await slider.press('ArrowRight')
  }
}

test('S1: a Yes shows who to talk to at once, and then the plan', async ({ page }) => {
  await travelToHour(page, 10)
  const email = await upToSafetyQuestion(page)
  await answerYes(page)
  await expect(help(page).getByText(message)).toBeVisible()
  for (const name of ['Call 999', 'Call 116 123', 'Text SHOUT to 85258', 'Call 111', 'Call 0808 808 8000']) {
    await expect(help(page).getByRole('link', { name })).toBeVisible()
  }
  await help(page).getByRole('button', { name: 'Continue' }).click()
  await expect(page).toHaveURL('/your-plan')
  await page.reload()
  await expect(page.getByRole('button', { name: 'Start this plan' })).toBeVisible()
  expect(await triggers(page, email)).toEqual(['s1'])
})

test('S1: a Yes shows help when nothing can be sent, and is on record once it can', async ({ page }) => {
  await travelToHour(page, 10)
  const email = await upToSafetyQuestion(page)
  await page.goto('/questionnaires/safety_question')
  await page.getByRole('radio', { name: 'Yes' }).check({ force: true })
  await page.route('**/api/**', (route) => route.fulfill({ status: 500 }))
  await page.getByRole('button', { name: 'Continue' }).click()
  await expect(help(page).getByText(message)).toBeVisible()
  await page.reload()
  await expect(help(page).getByText(message), 'after a reload').toBeVisible()
  await page.unroute('**/api/**')

  await page.goto('/')
  await expect(page, 'the question comes back').toHaveURL('/questionnaires')
  await answerYes(page)
  await help(page).getByRole('button', { name: 'Continue' }).click()
  await expect(page).toHaveURL('/your-plan')
  expect(await triggers(page, email)).toEqual(['s1'])
})

test('S1: a lost reply and a second try leave one record', async ({ page }) => {
  await travelToHour(page, 10)
  const email = await upToSafetyQuestion(page)
  await page.goto('/questionnaires/safety_question')
  // The backend saves it, but its reply never arrives.
  await page.route('**/safety_question/complete', async (route) => {
    await route.fetch()
    await route.abort()
  }, { times: 1 })
  await page.getByRole('radio', { name: 'Yes' }).check({ force: true })
  await page.getByRole('button', { name: 'Continue' }).click()
  await help(page).getByRole('button', { name: 'Continue' }).click()
  await travel(page, { hours: 20 })
  await page.getByRole('button', { name: 'Try again' }).click()
  await expect(page).toHaveURL('/your-plan')
  expect(await triggers(page, email)).toEqual(['s1'])
})

test('S2: five of the last seven check-ins at 9 or more, and then a week without interruptions', async ({ page }) => {
  await travelToHour(page, 10)
  const email = await joinWithPlan(page)
  // 8 is below the limit, and missed days don't count.
  for (const [stress, days] of [[9, 1], [8, 1], [10, 3], [9, 1], [8, 1], [9, 2]] as const) {
    expect((await checkIn(page, stress)).safety).toBeNull()
    await travel(page, { days })
  }
  await page.goto('/')
  await expect(card(page)).toBeHidden()
  await moveSliders(page, 8, 2)
  await expect(page.getByText('You can change this until midnight.')).toBeVisible()
  await expect(card(page)).toBeHidden()
  await page.getByRole('slider', { name: 'Stress' }).press('ArrowRight')
  await expect(help(page).getByText(message)).toBeVisible()
  await help(page).getByRole('button', { name: 'Continue' }).click()
  await expect(card(page)).toBeVisible()

  // Nothing new happened: only the card stays.
  await page.getByRole('slider', { name: 'Mood' }).press('ArrowRight')
  await page.waitForTimeout(3000)
  await expect(help(page)).toBeHidden()
  await page.reload()
  await expect(card(page)).toBeVisible()
  await expect(help(page)).toBeHidden()

  await travel(page, { days: 6 })
  expect((await checkIn(page, 9)).safety).toEqual({ trigger: 's2', display: 'card' })
  await travel(page, { days: 1 })
  await page.goto('/')
  await moveSliders(page, 9, 2)
  await expect(help(page).getByText(message)).toBeVisible()
  const events = await safetyEvents(page, email)
  expect(events.map(({ trigger, basedOn }) => ({ trigger, basedOn }))).toEqual([
    { trigger: 's2', basedOn: { daily_stress: [9, 9, 8, 9, 10, 8, 9] } },
    { trigger: 's2', basedOn: { daily_stress: [9, 9, 9, 9, 8, 9, 10] } },
  ])

  // Two calmer days are enough to end it.
  for (let day = 0; day < 3; day++) {
    await travel(page, { days: 1 })
    await checkIn(page, 3)
  }
  await page.goto('/')
  await expect(page.getByRole('heading', { name: 'How is today?' })).toBeVisible()
  await expect(card(page)).toBeHidden()
})

test('S2: shows help even when the user has already gone to another screen', async ({ page }) => {
  await travelToHour(page, 10)
  await joinWithPlan(page)
  for (let day = 0; day < 4; day++) {
    await checkIn(page, 9)
    await travel(page, { days: 1 })
  }
  await page.goto('/')
  await moveSliders(page, 9, 5)
  await page.getByRole('link', { name: 'History', exact: true }).filter({ visible: true }).click()
  await expect(help(page).getByText(message)).toBeVisible()
})

test('S3: 43 points of trait anxiety show help, 42 do not', async ({ page }) => {
  await travelToHour(page, 10)
  // 21 questions from 1 to 4
  const calm = await joinQuickly(page)
  for (const id of ['active_days', 'fitness', 'loneliness', 'pss10', 'sticsa_state']) await answerOne(page, id)
  expect((await answerOne(page, 'sticsa_trait', () => 2)).safety).toBeNull()
  expect(await triggers(page, calm)).toEqual([])

  await page.context().clearCookies()
  const email = await joinQuickly(page)
  for (const id of ['active_days', 'fitness', 'loneliness', 'pss10', 'sticsa_state']) await answerOne(page, id)
  await page.goto('/questionnaires/sticsa_trait')
  await page.getByRole('button', { name: 'Start', exact: true }).click()
  for (let question = 1; question <= 21; question++) {
    await expect(page.getByText(`Question ${question + 36} of`)).toBeVisible()
    await page.getByRole('group').getByRole('button').nth(question === 1 ? 2 : 1).click()
  }
  await expect(help(page).getByText(message)).toBeVisible()
  await help(page).getByRole('button', { name: 'Continue' }).click()
  await expect(page).toHaveURL('/questionnaires/mini_ipip')
  await answerAll(page)
  await page.goto('/')
  await page.getByRole('button', { name: 'Start this plan' }).click()
  await expect(card(page)).toBeVisible()
  expect((await safetyEvents(page, email)).map(({ trigger, basedOn }) => ({ trigger, basedOn }))).toEqual([{ trigger: 's3', basedOn: { sticsa_trait: [43] } }])
})

test('S3: perceived stress needs two high scores in a row', async ({ page }) => {
  await travelToHour(page, 10)
  const email = await joinWithPlan(page, perceivedStress(27))
  expect(await triggers(page, email)).toEqual([])
  await travel(page, { days: 28 })
  await page.goto('/questionnaires')
  for (const id of ['active_days', 'fitness', 'loneliness']) await answerOne(page, id)
  expect((await answerOne(page, 'pss10', perceivedStress(26))).safety).toBeNull()
  await answerOne(page, 'sticsa_state')
  await travel(page, { days: 28 })
  expect((await answerOne(page, 'pss10', perceivedStress(27))).safety).toBeNull()
  await travel(page, { days: 28 })
  expect((await answerOne(page, 'pss10', perceivedStress(40))).safety).toEqual({ trigger: 's3', display: 'screen' })
  await page.goto('/')
  await expect(card(page)).toBeVisible()
  await travel(page, { days: 27 })
  // Nobody stays signed in for more than 90 days.
  await signIn(page, email)
  await page.reload()
  await expect(card(page)).toBeVisible()
  await travel(page, { days: 1 })
  await page.reload()
  await expect(page.getByRole('heading', { name: 'How is today?' })).toBeVisible()
  await expect(card(page)).toBeHidden()
  expect((await safetyEvents(page, email)).map((event) => event.basedOn)).toEqual([{ pss10: [40, 27] }])
})

test('S4: help is on every screen and each time it is opened is on record', async ({ page }) => {
  await travelToHour(page, 10)
  const email = await joinWithPlan(page)
  const { slots } = await api<{ slots: { id: string }[] }>(page, 'GET', '/api/plan/week')
  const screens = ['/', '/plan', `/plan/${slots[0]?.id}/swap`, `/plan/${slots[0]?.id}/session`, '/history', '/settings', '/settings/plan', '/settings/account', '/settings/privacy', '/questionnaires', '/nothing-here']
  for (const screen of screens) {
    await page.goto(screen)
    // Its frame changes once when it has loaded, and a press in that very moment is lost (P-121).
    await expect(page.getByRole('heading', { level: 1 })).toBeVisible()
    await page.getByRole('link', { name: 'I need more help' }).filter({ visible: true }).click()
    await expect(help(page).getByText(message), screen).toBeVisible()
    await help(page).getByRole('button', { name: 'Close' }).click()
    await expect(page).toHaveURL(screen)
  }
  // Everything else is down: help still opens, and the record goes out later.
  await page.goto('/')
  await page.route('**/api/**', (route) => route.abort())
  await page.getByRole('link', { name: 'I need more help' }).filter({ visible: true }).click()
  await expect(help(page).getByRole('link', { name: 'Call 999' })).toBeVisible()
  await page.unroute('**/api/**')
  await page.goto('/')
  await expect(page.getByRole('heading', { name: 'How is today?' })).toBeVisible()
  await expect.poll(async () => page.evaluate(() => localStorage.getItem('alice.help-opened'))).toBeNull()
  const events = await safetyEvents(page, email)
  expect(events.map((event) => event.trigger)).toEqual(Array.from({ length: screens.length + 1 }, () => 's4'))
  expect(events.map((event) => event.openedFrom)).toEqual(['home', 'plan', 'plan', 'session', 'history', 'settings', 'settings', 'settings', 'settings', 'onboarding', 'onboarding', 'home'])
})
