import { expect, type Page, test } from '@playwright/test'
import type { Me, ProgrammeSessionDetail, Programmes } from '../src/api/types.ts'
import { answerQuestionnaires, join, watchForErrors } from './support.ts'

/** Calls the backend as the signed-in user, for what the browser has already shown once. */
const api = <R>(page: Page, method: string, path: string, body?: unknown): Promise<R> =>
  page.evaluate(
    async ([verb, url, json]) => {
      const token = /XSRF-TOKEN=([^;]+)/.exec(document.cookie)?.[1] ?? ''
      const headers = { 'Content-Type': 'application/json', 'X-XSRF-TOKEN': decodeURIComponent(token) }
      const answer = await fetch(url, { method: verb, headers, ...(json ? { body: json } : {}) })
      if (!answer.ok) throw new Error(`${answer.status} ${verb} ${url}`)
      return answer.json()
    },
    [method, path, body ? JSON.stringify(body) : ''] as const,
  )

/** Moves the backend and the browser together. */
async function travel(page: Page, days: number): Promise<void> {
  const now = (await (await page.request.get(`/local/time?forwardDays=${days}`)).json()) as string
  await page.clock.setSystemTime(new Date(now))
}

async function complete(page: Page, sessionId: string, more: object = {}): Promise<Programmes> {
  const path = `/api/programmes/sessions/${sessionId}`
  const activityId = (await api<ProgrammeSessionDetail>(page, 'GET', path)).choices[0]?.id
  const body = { completionId: crypto.randomUUID(), durationSeconds: 600, ...(activityId ? { activityId } : {}), ...more }
  return (await api<{ programmes: Programmes }>(page, 'POST', `${path}/complete`, body)).programmes
}

/** One session of the add-on a week, next to the three core sessions of the programme (R22). */
const addOnIn: Record<number, string> = { 2: 'AO-W1-S2', 3: 'AO-W2-S1', 4: 'AO-W2-S2', 5: 'AO-W3-S1', 6: 'AO-W3-S2', 7: 'AO-M-W4-S1' }

/** The rest of a week, and on to the next one. */
async function live(page: Page, week: number, core = [1, 2, 3]): Promise<void> {
  for (const session of core) await complete(page, `CP-W${week}-S${session}`)
  await complete(page, addOnIn[week] ?? '')
  await travel(page, 7)
}

/** Reads a text to its end. Other activities run on a clock, which is moved until they are over. */
async function play(page: Page): Promise<void> {
  await page.getByRole('button', { name: /^Start/ }).click()
  const read = page.getByRole('button', { name: 'I’ve read this' })
  if (await read.isVisible()) return read.click()
  await expect(async () => {
    await page.clock.fastForward('02:00')
    await expect(page.getByText('How was it for you?')).toBeVisible({ timeout: 100 })
  }).toPass()
  // Back to the time of the backend, which refuses events from the future.
  await travel(page, 0)
}

const finish = async (page: Page) => {
  await page.getByRole('button', { name: 'Finish' }).click()
  await expect(page.getByText('Saved. That’s')).toBeVisible()
}

const menu = (page: Page, name: string) => page.getByRole('link', { name, exact: true }).filter({ visible: true }).click()

/** High anxiety at the moment and a liking for structure lead to the Calm Programme (R05), all life areas to an add-on (R11). */
const suitedToCalm = (question: string) => {
  if (question.includes('/sticsa_state')) return 3
  if (question.includes('/sticsa_trait')) return 1
  // Its questions 3, 8, 13 and 18, after 57 others.
  if (question.includes('/mini_ipip')) return /Question (60|70) of/.test(question) ? 5 : /Question (65|75) of/.test(question) ? 1 : 2
  return question.includes('/life_areas') ? 8 : 2
}

test('the Calm Programme and an add-on, from the offer to the end', async ({ page }) => {
  test.setTimeout(240_000)
  await page.clock.install({ time: new Date((await (await page.request.get('/local/time')).json()) as string) })
  await join(page)
  const { asks } = await api<Me>(page, 'GET', '/api/me')
  test.skip(!asks.willingToFollowPlan, 'This backend doesn’t offer programmes. Start it with --alice.local.offer-programmes=true')
  const errors = watchForErrors(page)

  await test.step('accept the programme and an add-on next to it', async () => {
    await answerQuestionnaires(page, suitedToCalm)
    await expect(page.getByRole('heading', { name: 'The Calm Programme' })).toBeVisible()
    await expect(page.getByText('4 activities a week, up to 30 minutes each')).toBeVisible()
    await page.getByRole('button', { name: 'Start this plan' }).click()
    await expect(page.getByText('Week 1 of 8: Being present')).toBeVisible()
    await page.getByRole('link', { name: 'Have a look' }).click()
    await page.getByRole('radio', { name: 'Money worries' }).check()
    await page.getByRole('button', { name: 'Start these sessions' }).click()
    await expect(page.getByRole('heading', { level: 1, name: 'Your programmes' })).toBeVisible()
    await expect(page.getByText('Week 1 of 4, 0 of 2 sessions done')).toBeVisible()
  })

  await test.step('do the first session, and find it in the history', async () => {
    await menu(page, 'History')
    await expect(page.getByText('Activities you finish show up here.')).toBeVisible()
    await menu(page, 'Home')
    await page.getByRole('link', { name: 'Open Welcome: what mindfulness is' }).click()
    await play(page)
    await play(page)
    await page.getByRole('radio', { name: '4', exact: true }).check()
    await finish(page)
    await page.getByRole('link', { name: 'Back to the programme' }).click()
    await menu(page, 'History')
    await expect(page).toHaveTitle(/^History/)
    await expect(page.getByRole('listitem').filter({ hasText: 'Welcome: what mindfulness is' })).toContainText('Rated 4 of 5')
  })

  await test.step('the next week waits for its day, for a break and for the user', async () => {
    for (const session of ['CP-W1-S2', 'CP-W1-S3']) await complete(page, session)
    await page.goto('/programme/sessions/AO-M-W1-S1')
    await play(page)
    await finish(page)
    await page.goto('/programme/sessions/CP-W2-S1')
    await expect(page.getByText('This session isn’t open yet.')).toBeVisible()
    await travel(page, 7)
    await page.goto('/programme')
    await expect(page.getByText('Week 2 of 8, 0 of 4 sessions done')).toBeVisible()
    await page.getByRole('button', { name: 'Pause' }).first().click()
    await expect(page.getByRole('heading', { name: 'Paused for now' })).toBeVisible()
    await travel(page, 14)
    await page.reload()
    await page.getByRole('button', { name: 'Carry on with week 2' }).click()
    await expect(page.getByRole('link', { name: 'Open “How we see things”' })).toBeVisible()
  })

  await test.step('fewer days a week reach both programmes at once', async () => {
    await page.goto('/settings/plan')
    await page.getByRole('group', { name: 'How many days a week' }).getByRole('radio', { name: '3', exact: true }).check()
    await page.getByRole('button', { name: 'Save time' }).click()
    await expect(page.getByText('fit the new time from now on')).toBeVisible()
    await page.goto('/programme')
    const pace = page.getByRole('group', { name: 'Sessions a week' })
    await expect(pace.nth(0).getByRole('radio', { name: '3' })).toBeChecked()
    await expect(pace.nth(1).getByRole('radio', { name: '1' })).toBeChecked()
    await expect(page.getByRole('heading', { name: 'All 8 weeks' })).toHaveCount(2)
  })

  await test.step('week 4 asks its questions, and feeling better doesn’t end the programme', async () => {
    for (const week of [2, 3]) await live(page, week)
    await page.goto('/programme/sessions/CP-W4-S1')
    await play(page)
    await finish(page)
    await page.getByRole('link', { name: 'Answer them now' }).click()
    await answerQuestionnaires(page, () => 1)
    await page.goto('/your-plan')
    await page.getByRole('button', { name: 'Finish the programme first' }).click()
    await expect(page.getByText('Week 4 of 8: Stress and reactivity')).toBeVisible()
  })

  await test.step('the add-on ends with a new rating, and can be done again', async () => {
    await live(page, 4, [2, 3])
    for (const week of [5, 6, 7]) await live(page, week)
    const { addOn, addOnOffer } = await complete(page, 'AO-W4-S2', { areaRating: 7 })
    expect(addOn?.status).toBe('finished')
    expect(addOnOffer?.areas.map(({ area }) => area)).toContain('money')
  })

  await test.step('after week 8 a flexible week comes first, and starting again is possible', async () => {
    for (const session of [1, 2, 3]) await complete(page, `CP-W8-S${session}`)
    await page.goto('/programme')
    await expect(page.getByRole('heading', { name: 'You’ve come to the end of the eight weeks' })).toBeVisible()
    await expect(page.getByRole('button', { name: 'Start again from week 1' })).toBeVisible()
    await page.getByRole('button', { name: 'Go on with a flexible week' }).click()
    await expect(page.getByText('This is your flexible week.')).toBeVisible()
  })
  expect(errors.filter((error) => !error.includes('CP-W2-S1') && !error.includes('409'))).toEqual([])
})
