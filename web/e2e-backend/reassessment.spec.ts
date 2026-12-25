import { expect, type Page, test } from '@playwright/test'
import { watchForErrors } from './support.ts'
import { allocation, answerAll, answerOne, api, type Choose, joinQuickly, joinWithPlan, signIn, travel, travelToHour } from './time.ts'

type Due = { occasion: string | null; next: string | null; itemsTotal: number; itemsAnswered: number; questionnaires: { id: string; status: string; answered: number }[] }
type Week = { weekStart: string; slots: { id: string; status: string; activity: { id: string } }[] }

const due = (page: Page) => api<Due>(page, 'GET', '/api/assessments/due')
const week = (page: Page) => api<Week>(page, 'GET', '/api/plan/week')
const open = (page: Page, name: string) => page.getByRole('link', { name }).click()

/** Active, so not Move, and 6 of 9 for loneliness, so Connect (R08, R09). */
const lonely: Choose = (questionnaire) => ({ active_days: 5, loneliness: 2 })[questionnaire]
/** Active, not lonely, and in the middle of every Ryff scale: Calm (R10). */
const settled: Choose = (questionnaire) => ({ active_days: 5, loneliness: 1, ryff42: 4 })[questionnaire]

test('day 28: half answered, finished late, and the new focus replaces only what is not done', async ({ page }) => {
  const errors = watchForErrors(page)
  await travelToHour(page, 9)
  await joinWithPlan(page)
  expect((await allocation(page)).current).toMatchObject({ plan: 'flexible', focusAreas: ['move'] })
  await travel(page, { days: 27 })
  expect(await due(page)).toMatchObject({ occasion: null, next: null })
  await page.goto('/')
  await expect(page.getByRole('heading', { name: 'How is today?' })).toBeVisible()
  await expect(page.getByRole('link', { name: 'Answer them' })).toBeHidden()

  await travel(page, { days: 1 })
  await page.reload()
  await expect(page.getByText('36 questions')).toBeVisible()
  await open(page, 'Answer them')
  await open(page, 'Start')
  // Two parts and the middle of the third
  await expect(page).toHaveURL('/questionnaires/active_days')
  await answerOne(page, 'active_days', lonely)
  await answerOne(page, 'fitness', lonely)
  await page.goto('/questionnaires/loneliness')
  await page.getByRole('group').getByRole('button').nth(1).click()
  await expect(page.getByText('Question 4 of 36')).toBeVisible()
  await expect.poll(async () => (await due(page)).itemsAnswered).toBe(3)
  await page.goto('/')
  await expect(page.getByText('33 questions')).toBeVisible()

  // Three days later, the part in the middle starts again. The finished ones stay.
  await travel(page, { days: 3 })
  await page.reload()
  await expect(page.getByText('34 questions')).toBeVisible()
  await open(page, 'Carry on')
  await open(page, 'Carry on')
  await expect(page.getByText('Question 3 of 36')).toBeVisible()
  for (const id of ['loneliness', 'pss10']) await answerOne(page, id, lonely)
  const before = await week(page)
  await api(page, 'POST', `/api/plan/slots/${before.slots[0]?.id}/complete`, { completionId: crypto.randomUUID(), durationSeconds: 600, stoppedEarly: false })
  await page.goto('/questionnaires/sticsa_state')
  await page.getByRole('button', { name: 'Start', exact: true }).click()
  for (let question = 16; question <= 36; question++) {
    await expect(page.getByText(`Question ${question} of 36`)).toBeVisible()
    await page.getByRole('group').getByRole('button').first().click()
  }
  await expect(page).toHaveURL('/your-plan')
  await expect(page.getByRole('heading', { name: 'A change to your plan?' })).toBeVisible()
  await expect(page.getByText('Until now')).toBeVisible()
  expect(await week(page), 'nothing changes before the answer').toMatchObject({ weekStart: before.weekStart, slots: before.slots.map(({ id }) => ({ id })) })

  await page.getByRole('button', { name: 'Change to this plan' }).click()
  await expect(page).toHaveURL('/')
  await expect(page.getByRole('heading', { name: '1 of 3 this week' })).toBeVisible()
  expect((await allocation(page)).current).toMatchObject({ focusAreas: ['connect'] })
  const after = await week(page)
  expect(after.slots.find((slot) => slot.status === 'done')?.id).toBe(before.slots[0]?.id)
  expect(after.slots.map((slot) => slot.activity.id)).toContain('CAL-02')
  expect(await due(page)).toMatchObject({ occasion: null })
  expect(errors).toEqual([])
})

test('declined on day 28: the plan stays, and day 56 offers it again', async ({ page }) => {
  await travelToHour(page, 9)
  await joinWithPlan(page)
  const plan = (await allocation(page)).current
  await travel(page, { days: 28 })
  await answerAll(page, lonely)
  await page.goto('/')
  await open(page, 'Have a look')
  await page.getByRole('button', { name: 'Keep my plan as it is' }).click()
  await expect(page).toHaveURL('/')
  await expect(page.getByRole('heading', { name: 'A new suggestion for your plan' })).toBeHidden()
  expect(await allocation(page)).toEqual({ offer: null, current: plan })

  await travel(page, { days: 28 })
  await page.goto('/')
  await expect(page.getByText('78 questions')).toBeVisible()
  await answerAll(page, lonely)
  expect((await allocation(page)).offer).toMatchObject({ reason: 'reassessment', focusAreas: ['connect'] })
  // Another focus than the one that was suggested
  await page.goto('/your-plan')
  await page.getByRole('button', { name: 'Change the focus' }).click()
  await page.getByRole('radio', { name: 'Calm' }).check({ force: true })
  await page.getByRole('button', { name: 'Use this focus' }).click()
  await expect(page.getByText('You chose this focus yourself.')).toBeVisible()
  await page.getByRole('button', { name: 'Change to this plan' }).click()
  await expect(page).toHaveURL('/')
  expect(await allocation(page)).toMatchObject({ offer: null, current: { focusAreas: ['calm'] } })

  // From now on, only the ten questions a month, which change nothing by themselves.
  await travel(page, { days: 28 })
  await page.goto('/')
  await expect(page.getByText('10 questions')).toBeVisible()
  await answerAll(page, lonely)
  expect((await allocation(page)).offer).toBeNull()
})

test('the same result on day 28 offers nothing', async ({ page }) => {
  await travelToHour(page, 9)
  await joinWithPlan(page, settled)
  const plan = (await allocation(page)).current
  expect(plan).toMatchObject({ focusAreas: ['calm'] })
  await travel(page, { days: 28 })
  await answerAll(page, settled)
  expect(await allocation(page)).toEqual({ offer: null, current: plan })
})

test('questions nobody answers for weeks give way to the next ones', async ({ page }) => {
  await travelToHour(page, 9)
  const email = await joinWithPlan(page)
  await travel(page, { days: 28 })
  await page.goto('/')
  await open(page, 'Answer them')
  await open(page, 'Later')
  await expect(page).toHaveURL('/')
  await answerOne(page, 'active_days', lonely)
  await travel(page, { days: 27 })
  expect(await due(page)).toMatchObject({ occasion: 'week_4', itemsAnswered: 1 })
  await answerOne(page, 'pss10')
  await travel(page, { days: 1 })
  // The PSS-10 of yesterday counts for day 56 as well (D-42). The rest is asked anew.
  expect(await due(page)).toMatchObject({ occasion: 'week_8', itemsTotal: 78, itemsAnswered: 10 })
  await travel(page, { days: 28 })
  await signIn(page, email)
  expect(await due(page)).toMatchObject({ occasion: 'monthly', itemsTotal: 10, itemsAnswered: 0 })
})

test('an early part that is asked again after a week: every screen counts the same answers (D-42)', async ({ page }) => {
  await travelToHour(page, 9)
  await joinQuickly(page)
  for (let { next } = await due(page); next !== null && next !== 'safety_question'; { next } = await due(page)) await answerOne(page, next)
  await travel(page, { days: 8 })
  expect(await due(page)).toMatchObject({ next: 'sticsa_state', itemsTotal: 120, itemsAnswered: 98 })
  await page.goto('/questionnaires')
  await expect(page.getByText('98 of 120 questions answered')).toBeVisible()
  await open(page, 'Carry on')
  await expect(page).toHaveURL('/questionnaires/sticsa_state')
  await expect(page.getByText('98 of 120 questions answered')).toBeVisible()
  await page.getByRole('button', { name: 'Start', exact: true }).click()
  await expect(page.getByText('Question 99 of 120')).toBeVisible()
})
