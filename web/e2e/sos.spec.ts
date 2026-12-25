import { expect, type Page, test } from '@playwright/test'
import { test as withConnection } from './connection.ts'
import { expectFitsNarrowPhone, expectNoViolations, freezeClock, open } from './support.ts'

const sos = (page: Page) => page.getByRole('link', { name: /^SOS/ }).filter({ visible: true })
const used = (page: Page) => page.waitForRequest('**/api/sos/uses')
const back = (page: Page) => page.getByRole('button', { name: 'Go back' })

for (const [path, screen] of [['/', 'home'], ['/plan', 'plan'], ['/history', 'history'], ['/settings', 'settings']] as const) {
  test(`one tap opens SOS from ${path}, with the suggestion of the backend`, async ({ page }) => {
    await open(page, 'home', path)
    const opened = page.waitForRequest('**/api/events')
    await sos(page).click()
    await expect(page.getByRole('heading', { name: 'Take a moment' })).toBeFocused()
    await expect(page.getByRole('heading', { name: 'Box breathing' })).toBeVisible()
    expect((await opened).postDataJSON()).toMatchObject({ events: [{ name: 'sos_opened', properties: { entry_screen: screen } }] })
  })
}

test('another exercise, a rating before and after, and one record of it all', async ({ page }) => {
  await page.clock.install()
  await open(page, 'home', '/plan')
  await sos(page).click()
  await page.getByRole('radio', { name: /Resonance/ }).check()
  await page.getByRole('slider', { name: 'Stress before you start' }).press('ArrowRight')
  await expect(page.getByRole('slider')).toHaveAttribute('aria-valuetext', '5 of 10')
  await page.getByRole('button', { name: /^Start/ }).click()
  await expect(page.getByRole('heading', { name: 'Resonance breathing' })).toBeFocused()
  await page.clock.fastForward(60_000)
  await page.getByRole('button', { name: 'Pause' }).click()
  await page.clock.fastForward(60_000)
  await page.getByRole('button', { name: 'Carry on' }).click()
  await page.clock.fastForward(121_000)
  await expect(page.getByRole('heading', { name: 'How do you feel now?' })).toBeFocused()
  await page.getByRole('slider', { name: 'Stress right now' }).press('ArrowRight')
  const request = used(page)
  await back(page).click()
  const use = (await request).postDataJSON() as { durationSeconds: number }
  expect(use).toMatchObject({ exerciseId: 'SOS-03', before: 5, after: 5, entryScreen: 'plan' })
  expect(use.durationSeconds).toBeGreaterThanOrEqual(180)
  expect(use.durationSeconds).toBeLessThan(200)
  await expect(page).toHaveURL('/plan')
})

test('each stage starts at its top, on the smallest phone too', async ({ page }) => {
  await page.setViewportSize({ width: 320, height: 500 })
  await open(page, 'home')
  await sos(page).click()
  await page.getByRole('radio', { name: /Resonance/ }).check()
  await page.getByRole('button', { name: /^Start/ }).click()
  await expect(page.getByRole('heading', { name: 'Resonance breathing' })).toBeInViewport()
  await page.getByRole('button', { name: 'Stop here' }).click()
  await expect(page.getByRole('heading', { name: 'How do you feel now?' })).toBeInViewport()
})

test('both ratings are optional, and closing halfway counts as well', async ({ page }) => {
  await open(page, 'home')
  await sos(page).click()
  await page.getByRole('button', { name: /^Start/ }).click()
  const request = used(page)
  await page.getByRole('button', { name: 'Close' }).click()
  expect((await request).postDataJSON()).toMatchObject({ exerciseId: 'SOS-01', before: null, after: null })
  await expect(page).toHaveURL('/')
})

test('every stage is accessible and fits', async ({ page }) => {
  await open(page, 'home')
  const good = async () => {
    await expectNoViolations(page)
    await expectFitsNarrowPhone(page)
  }
  await sos(page).click()
  await good()
  await page.getByRole('button', { name: /^Start/ }).click()
  await good()
  await page.getByRole('button', { name: 'Stop here' }).click()
  await good()
})

test('the suggestion for someone goes when their session ends elsewhere', async ({ page }) => {
  await open(page, 'home')
  await sos(page).click()
  await expect(page.getByRole('heading', { name: 'Box breathing' })).toBeVisible()
  await page.getByRole('button', { name: 'Close' }).click()
  await page.context().clearCookies({ name: 'MOCK' })
  await page.getByRole('link', { name: 'History' }).click()
  await expect(page).toHaveURL('/welcome')
  await sos(page).click()
  await expect(page.getByRole('heading', { name: 'Cyclic sighing' })).toBeVisible()
})

test('SOS works signed out and records nothing', async ({ page }) => {
  let calls = 0
  await page.route(/api\/(sos|events)/, (route) => {
    calls++
    return route.abort()
  })
  await open(page, 'signed-out')
  await sos(page).click()
  await expect(page.getByRole('heading', { name: 'Cyclic sighing' })).toBeVisible()
  await expect(page.getByRole('radio')).toHaveCount(3)
  await page.getByRole('button', { name: /^Start/ }).click()
  await page.getByRole('button', { name: 'Stop here' }).click()
  await back(page).click()
  await expect(page).toHaveURL('/welcome')
  expect(calls).toBe(0)
})

test.describe('with no network', () => {
  withConnection.use({ serviceWorkers: 'allow' })

  withConnection('SOS runs from the stored app, and the record follows later', async ({ page, connection }) => {
    await open(page, 'home')
    await page.evaluate(() => navigator.serviceWorker.ready)
    await expect.poll(() => page.evaluate(() => navigator.serviceWorker.controller !== null)).toBe(true)
    await connection.cut()
    // Loaded before: the suggestion is still there.
    await sos(page).click()
    await expect(page.getByRole('heading', { name: 'Box breathing' })).toBeVisible()
    // Opened from nothing: the exercises that come with the app.
    await page.goto('/sos')
    await page.getByRole('radio', { name: /Box/ }).check()
    await page.getByRole('button', { name: /^Start/ }).click()
    await page.getByRole('button', { name: 'Stop here' }).click()
    await page.getByRole('slider').press('ArrowRight')
    await back(page).click()

    const request = used(page)
    await connection.restore()
    await page.goto('/')
    expect((await request).postDataJSON()).toMatchObject({ exerciseId: 'SOS-01', after: 5 })
  })
})

test('closing the tab halfway counts as a use, and is sent on the next visit', async ({ page }) => {
  await open(page, 'home')
  await page.getByRole('link', { name: /^SOS/ }).filter({ visible: true }).click()
  await page.getByRole('button', { name: /^Start/ }).click()
  await expect(page.getByRole('button', { name: 'Stop here' })).toBeVisible()
  await page.waitForTimeout(1200)
  const sent = page.waitForRequest('**/api/sos/uses')
  await page.goto('/history')
  expect((await sent).postDataJSON()).toMatchObject({ durationSeconds: 1, after: null })
})

test('hours asleep in a pocket don’t count', async ({ page }) => {
  await page.clock.install()
  await open(page, 'home')
  await freezeClock(page)
  await sos(page).click()
  await page.getByRole('button', { name: /^Start/ }).click()
  await page.clock.fastForward(2 * 3600_000)
  const request = used(page)
  await back(page).click()
  expect((await request).postDataJSON().durationSeconds).toBe(192)
})
