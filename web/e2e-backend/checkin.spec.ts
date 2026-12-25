import { expect, type Page, test } from '@playwright/test'
import { backendTime, checkinOf, newUser, tap, travel, watchForErrors } from './support.ts'

const dayIn = (time: Date, timeZone: string) => new Intl.DateTimeFormat('en-CA', { timeZone }).format(time)
const today = async (page: Page, timeZone = 'Europe/London') => dayIn(await backendTime(page), timeZone)
const inWords = (day: string) => new Intl.DateTimeFormat('en-GB', { weekday: 'long', day: 'numeric', month: 'long', timeZone: 'UTC' }).format(new Date(day))

const saved = (page: Page) => page.getByText('You can change this until midnight.')
const slider = (page: Page, name: string) => page.getByRole('slider', { name })

/** Moves on to this time of the day in London, tomorrow if it has passed. */
async function travelToHour(page: Page, hour: number) {
  const now = Number(new Intl.DateTimeFormat('en-GB', { timeZone: 'Europe/London', hour: 'numeric' }).format(await backendTime(page)))
  await travel(page, { hours: (hour - now + 24) % 24 })
}

test('a check-in saves itself, can be changed, and shows in the trend', async ({ page }) => {
  const errors = watchForErrors(page)
  await newUser(page)
  await page.goto('/')
  await expect(page.getByText('Your check-ins show up here, from the first one on.')).toBeVisible()
  await tap(page, 'Stress', 7)
  await expect(page.getByText('Tap each line where it feels right.')).toBeVisible()
  await tap(page, 'Mood', 4)
  await expect(saved(page)).toBeVisible()
  expect(await checkinOf(page, await today(page))).toEqual({ stress: 7, mood: 4 })

  await tap(page, 'Stress', 0)
  await expect.poll(async () => checkinOf(page, await today(page))).toEqual({ stress: 0, mood: 4 })
  await page.getByText('See this as a table').click()
  await expect(page.getByRole('row').nth(1)).toHaveText(`${inWords(await today(page))}04`)
  await page.reload()
  await expect(slider(page, 'Stress')).toHaveAttribute('aria-valuetext', '0 of 10')
  await expect(slider(page, 'Mood')).toHaveAttribute('aria-valuetext', '4 of 10')
  expect(errors).toEqual([])
})

test('a check-in that could not be saved goes out later', async ({ page }) => {
  await newUser(page)
  await page.goto('/')
  await page.route('**/api/checkins/*', (route) => route.abort())
  await tap(page, 'Stress', 6)
  await tap(page, 'Mood', 3)
  await expect(page.getByText('This isn’t saved yet.')).toBeVisible()
  await page.unroute('**/api/checkins/*')
  await page.getByRole('button', { name: 'Try again' }).click()
  await expect(saved(page)).toBeVisible()
  expect(await checkinOf(page, await today(page))).toEqual({ stress: 6, mood: 3 })

  await page.route('**/api/checkins/*', (route) => route.abort())
  await tap(page, 'Mood', 8)
  await expect(page.getByText('This isn’t saved yet.')).toBeVisible()
  await page.unroute('**/api/checkins/*')
  await page.getByRole('link', { name: 'Plan', exact: true }).click()
  await expect.poll(async () => checkinOf(page, await today(page))).toEqual({ stress: 6, mood: 8 })
})

test('two windows don’t undo each other’s changes', async ({ page, context }) => {
  await newUser(page)
  await page.goto('/')
  await tap(page, 'Stress', 7)
  await tap(page, 'Mood', 4)
  await expect(saved(page)).toBeVisible()
  const other = await context.newPage()
  await other.goto('/')
  await expect(slider(other, 'Stress')).toHaveAttribute('aria-valuetext', '7 of 10')

  await page.bringToFront()
  await tap(page, 'Stress', 2)
  await expect.poll(async () => checkinOf(page, await today(page))).toEqual({ stress: 2, mood: 4 })
  await other.bringToFront()
  // The browser under test never hides a window, so say what a real one says.
  await other.evaluate(() => document.dispatchEvent(new Event('visibilitychange', { bubbles: true })))
  await expect(slider(other, 'Stress')).toHaveAttribute('aria-valuetext', '2 of 10')
  await tap(other, 'Mood', 9)
  await expect.poll(async () => checkinOf(page, await today(page))).toEqual({ stress: 2, mood: 9 })
})

test('a page left open past midnight moves on, and a late check-in keeps its day', async ({ page }) => {
  await newUser(page)
  await travelToHour(page, 23)
  const before = await today(page)
  await page.goto('/')
  await expect(page.getByRole('heading', { level: 1 })).toHaveText(inWords(before))
  await page.route('**/api/checkins/*', (route) => route.abort())
  await tap(page, 'Stress', 5)
  await tap(page, 'Mood', 6)
  await expect(page.getByText('This isn’t saved yet.')).toBeVisible()

  await travel(page, { hours: 1 })
  await page.unroute('**/api/checkins/*')
  const after = await today(page)
  expect(after > before).toBe(true)
  await expect(page.getByRole('heading', { level: 1 })).toHaveText(inWords(after), { timeout: 25_000 })
  await expect.poll(() => checkinOf(page, before)).toEqual({ stress: 5, mood: 6 })
  await expect(slider(page, 'Stress')).toHaveAttribute('aria-valuetext', 'Not answered yet')
  await tap(page, 'Stress', 1)
  await tap(page, 'Mood', 10)
  await expect(saved(page)).toBeVisible()
  expect(await checkinOf(page, after)).toEqual({ stress: 1, mood: 10 })
  expect(await checkinOf(page, before)).toEqual({ stress: 5, mood: 6 })
})

test('days follow the user’s time zone and not the browser’s', async ({ page }) => {
  const errors = watchForErrors(page)
  await newUser(page, { timeZone: 'America/Los_Angeles' })
  await travelToHour(page, 4)
  const there = await today(page, 'America/Los_Angeles')
  expect(there < (await today(page))).toBe(true)
  await page.goto('/')
  await expect(page.getByRole('heading', { level: 1 })).toHaveText(inWords(there))
  await tap(page, 'Stress', 3)
  await tap(page, 'Mood', 7)
  await expect(saved(page)).toBeVisible()
  expect(await checkinOf(page, there)).toEqual({ stress: 3, mood: 7 })

  // Back home, where it is a day later already.
  await page.goto('/settings/account')
  await expect(page.getByText('Your days start and end at midnight in Los Angeles.')).toBeVisible()
  await page.getByRole('button', { name: 'Use London, as on this device' }).click()
  await expect(page.getByText('Your days follow London time now.')).toBeVisible()
  await page.getByRole('link', { name: 'Home', exact: true }).click()
  await expect(page.getByRole('heading', { level: 1 })).toHaveText(inWords(await today(page)))
  await expect(slider(page, 'Stress')).toHaveAttribute('aria-valuetext', 'Not answered yet')
  expect(errors).toEqual([])
})

test('a device with the wrong date says so, and saves once it is right', async ({ page }) => {
  await newUser(page)
  await page.goto('/')
  await page.clock.setSystemTime(new Date((await backendTime(page)).getTime() - 3 * 24 * 3600_000))
  await tap(page, 'Stress', 9)
  await tap(page, 'Mood', 2)
  await expect(page.getByText('the date or time on this device seems to be wrong')).toBeVisible()
  await page.clock.setSystemTime(await backendTime(page))
  await page.getByRole('button', { name: 'Try again' }).click()
  await expect(saved(page)).toBeVisible()
  expect(await checkinOf(page, await today(page))).toEqual({ stress: 9, mood: 2 })
})
