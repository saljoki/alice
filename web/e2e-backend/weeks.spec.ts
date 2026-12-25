import { expect, type Page, test } from '@playwright/test'
import { watchForErrors } from './support.ts'
import { api, checkIn, joinWithPlan, signIn, travel, travelToHour } from './time.ts'

type Slot = { id: string; status: string; activity: { id: string; name: string } }
type Week = { weekStart: string; weekEnd: string; done: number; total: number; slots: Slot[] }

const thisWeek = (page: Page) => api<Week>(page, 'GET', '/api/plan/week')
const activities = ({ slots }: Week) => slots.map((slot) => slot.activity.id)
const dayIn = (now: Date, timeZone: string) => new Intl.DateTimeFormat('en-CA', { timeZone }).format(now)
const heading = (now: Date, timeZone: string) => new Intl.DateTimeFormat('en-GB', { timeZone, weekday: 'long', day: 'numeric', month: 'long' }).format(now)

/** Ten in the morning (UTC) of the next day with this name. */
async function travelToWeekday(page: Page, weekday: 'Mon' | 'Wed'): Promise<Date> {
  const now = await travelToHour(page, 10)
  const days = (({ Mon: 1, Wed: 3 })[weekday] - now.getUTCDay() + 7) % 7
  return travel(page, { days })
}

/** The browser tells the page this when someone comes back to it. */
const comeBack = (page: Page) => page.evaluate(() => document.dispatchEvent(new Event('visibilitychange', { bubbles: true })))

async function doAndRate(page: Page, slot: Slot | undefined, rating: number): Promise<void> {
  await api(page, 'POST', `/api/plan/slots/${slot?.id}/complete`, { completionId: crypto.randomUUID(), durationSeconds: 600, stoppedEarly: false })
  await api(page, 'POST', `/api/plan/slots/${slot?.id}/rating`, { rating })
}

test('a plan that starts on a Wednesday ends on Sunday, and Monday brings a new week to a page that stayed open', async ({ page }) => {
  const errors = watchForErrors(page)
  const wednesday = await travelToWeekday(page, 'Wed')
  await joinWithPlan(page)
  const first = await thisWeek(page)
  const sunday = new Date(wednesday.getTime() + 4 * 86_400_000)
  expect(first).toMatchObject({ weekStart: dayIn(wednesday, 'Europe/London'), weekEnd: dayIn(sunday, 'Europe/London'), done: 0, total: 3 })
  await checkIn(page, 4)

  // Sunday, 21:00 UTC. That is still Sunday in London, summer or winter.
  await travel(page, { days: 4, hours: 11 })
  await page.goto('/')
  await expect(page.getByRole('heading', { level: 1, name: heading(sunday, 'Europe/London') })).toBeVisible()
  const shown = page.getByRole('region', { name: /this week/ })
  await expect(shown).toContainText(first.slots[1]?.activity.name ?? '')
  expect(await thisWeek(page)).toEqual(first)

  const monday = await travel(page, { hours: 4 })
  await comeBack(page)
  await expect(page.getByRole('heading', { level: 1, name: heading(monday, 'Europe/London') })).toBeVisible()
  const second = await thisWeek(page)
  expect(second.weekStart).toBe(dayIn(monday, 'Europe/London'))
  expect(second.slots[1]?.activity.id).not.toBe(first.slots[1]?.activity.id)
  await expect(shown).toContainText(second.slots[1]?.activity.name ?? '')
  await expect(page.getByText('Tap each line where it feels right.')).toBeVisible()
  expect(errors).toEqual([])
})

test('a check-in on a page that was left open over Sunday night brings the new day and the new week', async ({ page }) => {
  await travelToWeekday(page, 'Wed')
  await joinWithPlan(page)
  await travel(page, { days: 4 })
  const first = await thisWeek(page)
  await page.goto('/')
  const shown = page.getByRole('region', { name: /this week/ })
  await expect(shown).toContainText(first.slots[1]?.activity.name ?? '')
  const monday = await travel(page, { days: 1 })
  for (const name of ['Stress', 'Mood']) await page.getByRole('slider', { name }).press('End')
  await expect(page.getByRole('heading', { level: 1, name: heading(monday, 'Europe/London') })).toBeVisible()
  await expect(page.getByText('Tap each line where it feels right.')).toBeVisible()
  await expect(shown).toContainText((await thisWeek(page)).slots[1]?.activity.name ?? '')
})

test('someone who comes back after 20 days finds one new week and no reproach', async ({ page }) => {
  const errors = watchForErrors(page)
  await travelToWeekday(page, 'Mon')
  const email = await joinWithPlan(page)
  const first = await thisWeek(page)
  await checkIn(page, 6)
  const now = await travel(page, { days: 20 })
  await page.goto('/')
  await expect(page.getByRole('heading', { level: 1, name: heading(now, 'Europe/London') })).toBeVisible()
  await expect(page.getByRole('heading', { name: '0 of 3 this week' })).toBeVisible()
  await expect(page.getByText(/missed|streak/i)).toBeHidden()
  const week = await thisWeek(page)
  // The 20th day is a Sunday.
  expect(week.weekEnd).toBe(dayIn(now, 'Europe/London'))
  expect(week.slots[1]?.activity.id).not.toBe(first.slots[1]?.activity.id)
  expect(errors).toEqual([])

  // After 30 days without use, the session is over, but nothing else is.
  await travel(page, { days: 31 })
  await page.goto('/')
  await expect(page).toHaveURL('/welcome')
  await signIn(page, email)
  await page.goto('/')
  await expect(page.getByRole('heading', { name: '0 of 3 this week' })).toBeVisible()
  await expect(page.getByRole('link', { name: 'Answer them' })).toBeVisible()
})

/**
 * D-47 by hand, for someone whose focus is Move. Both Move activities are recommended to them, so each starts with two
 * ratings of 3.5. Just walk gets a 2 every week and stress rises by 2 the next day. Walking meditation gets a 5 and
 * nothing changes.
 *
 *   week  Just walk                                Walking meditation
 *   2     (7 + 2) / 3 = 3.00                       (7 + 5) / 3 = 4.00
 *   3     (7 + 4) / 4 = 2.75                       (7 + 10) / 4 = 4.25
 *   4     (7 + 6) / 5 = 2.60, less 0.5 = 2.10      (7 + 15) / 5 = 4.40, less 0 = 4.40
 *
 * 2.1 is below 2.5, so in week 4 Just walk drops out and a Calm activity takes its place.
 */
test('ratings and the stress of the next day change the coming weeks', async ({ page }) => {
  test.slow()
  await travelToWeekday(page, 'Mon')
  await joinWithPlan(page)
  const calm = new Set<string>()
  for (const [walk, meditation, dayOfWalk, dayOfMeditation] of [[0, 2, 0, 2], [2, 0, 0, 2], [2, 0, 0, 2]] as const) {
    const { slots } = await thisWeek(page)
    expect([slots[walk]?.activity.id, slots[meditation]?.activity.id]).toEqual(['MOV-05', 'CAL-06'])
    calm.add(slots[1]?.activity.id ?? '')
    for (let day = 0; day < 7; day++) {
      await checkIn(page, day === 1 ? 5 : 3)
      if (day === dayOfWalk) await doAndRate(page, slots[walk], 2)
      // Stress is 3 on this day and on the next.
      if (day === dayOfMeditation) await doAndRate(page, slots[meditation], 5)
      await travel(page, { days: 1 })
    }
  }
  expect(calm.size, 'a new Calm activity every week').toBe(3)
  const [first, second, third] = activities(await thisWeek(page))
  expect(first).toBe('CAL-06')
  expect([...calm, 'MOV-05']).not.toContain(second)
  expect([...calm, 'MOV-05']).not.toContain(third)
  // It is only a suggestion: the user can still take it back.
  const week = await thisWeek(page)
  const { alternatives } = await api<{ alternatives: { id: string }[] }>(page, 'GET', `/api/plan/slots/${week.slots[0]?.id}/alternatives`)
  expect(alternatives.map((activity) => activity.id)).toContain('MOV-05')
})

// 14 hours ahead of UTC, and 11 behind.
for (const timeZone of ['Pacific/Kiritimati', 'Pacific/Pago_Pago']) {
  test.describe(timeZone, () => {
    test.use({ timezoneId: timeZone })
    test('days and weeks follow the clock on the wall', async ({ page }) => {
      const errors = watchForErrors(page)
      // An hour before midnight there
      let now = await travelToHour(page, timeZone === 'Pacific/Kiritimati' ? 9 : 10)
      await joinWithPlan(page)
      const today = dayIn(now, timeZone)
      await page.goto('/')
      await expect(page.getByRole('heading', { level: 1, name: heading(now, timeZone) })).toBeVisible()
      for (const name of ['Stress', 'Mood']) await page.getByRole('slider', { name }).press('End')
      await expect(page.getByText('You can change this until midnight.')).toBeVisible()
      now = await travel(page, { hours: 1 })
      await comeBack(page)
      await expect(page.getByRole('heading', { level: 1, name: heading(now, timeZone) })).toBeVisible()
      await expect(page.getByText('Tap each line where it feels right.')).toBeVisible()
      await checkIn(page, 2)
      const { days } = await api<{ days: { date: string; checkin: { stress: number } | null }[] }>(page, 'GET', '/api/checkins?days=2')
      expect(days.map(({ date, checkin }) => [date, checkin?.stress])).toEqual([[today, 10], [dayIn(now, timeZone), 2]])
      const before = await thisWeek(page)
      now = await travel(page, { days: 14 })
      const after = await thisWeek(page)
      expect(after.weekStart > before.weekEnd).toBe(true)
      expect(new Date(`${after.weekStart}T00:00Z`).getUTCDay()).toBe(1)
      expect(after.weekStart <= dayIn(now, timeZone) && dayIn(now, timeZone) <= after.weekEnd).toBe(true)
      expect(errors).toEqual([])
    })
  })
}

/** Hours ahead of UTC at noon. */
const hoursAhead = (noon: Date) => Number(new Intl.DateTimeFormat('en-GB', { timeZone: 'Europe/London', hour: 'numeric', hourCycle: 'h23' }).format(noon)) - 12

test('a check-in keeps its day when the clocks change', async ({ page }) => {
  test.slow()
  await travelToHour(page, 10)
  const email = await joinWithPlan(page)
  for (let change = 0; change < 2; change++) {
    let now = await travel(page)
    // To 12:00 UTC on the Saturday before the next change
    let days = 0
    const noon = (after: number) => new Date(Date.UTC(now.getUTCFullYear(), now.getUTCMonth(), now.getUTCDate() + after, 12))
    while (hoursAhead(noon(days + 1)) === hoursAhead(noon(days))) days++
    now = await travel(page, { days, hours: (12 - now.getUTCHours() + 24) % 24 })
    expect(now.getUTCDay(), 'the clocks change on a Sunday').toBe(6)
    await signIn(page, email)
    // Sunday 01:00, 12:00 and 23:00 UTC, which is Monday in London once summer time has begun, and Monday 12:00.
    const byDay = new Map<string, number>()
    for (const [hours, stress] of [[13, 1], [11, 2], [11, 3], [13, 4]] as const) {
      now = await travel(page, { hours })
      byDay.set(dayIn(now, 'Europe/London'), stress)
      await page.goto('/')
      await expect(page.getByRole('heading', { level: 1, name: heading(now, 'Europe/London') })).toBeVisible()
      await checkIn(page, stress)
    }
    const { days: saved } = await api<{ days: { date: string; checkin: { stress: number } | null }[] }>(page, 'GET', `/api/checkins?days=${byDay.size}`)
    expect(saved.map(({ date, checkin }) => [date, checkin?.stress])).toEqual([...byDay])
  }
})
