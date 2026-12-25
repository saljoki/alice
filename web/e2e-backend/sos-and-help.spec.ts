import { expect, type Page, test } from '@playwright/test'
import { test as withConnection } from '../e2e/connection.ts'
import { call, exported, newUser, signIn, tap, watchForErrors } from './support.ts'

const sosUses = async (page: Page) => (await exported(page, 'activities')).sosExercises!

test('SOS notes how it went, once, whatever way it ends', async ({ page }) => {
  const errors = watchForErrors(page)
  await newUser(page)
  await page.goto('/')
  await page.getByRole('link', { name: /^SOS/ }).click()
  await tap(page, 'Stress before you start', 8)
  await page.getByRole('button', { name: /^Start/ }).click()
  await page.clock.setSystemTime((await page.evaluate(() => Date.now())) + 70_000)
  await page.waitForTimeout(400)
  await page.getByRole('button', { name: 'Stop here' }).click()
  await tap(page, 'Stress right now', 3)
  await page.getByRole('button', { name: 'Go back' }).click()
  await expect(page.getByRole('heading', { name: 'How is today?' })).toBeVisible()
  await expect.poll(() => sosUses(page)).toHaveLength(1)
  expect((await sosUses(page))[0]).toMatchObject({ ratingBefore: 8, ratingAfter: 3, openedFrom: 'home' })
  expect(Number((await sosUses(page))[0]!.durationSeconds)).toBeGreaterThanOrEqual(70)

  // Closed halfway, without any rating.
  await page.getByRole('link', { name: 'Plan', exact: true }).click()
  await page.getByRole('link', { name: /^SOS/ }).click()
  await page.getByRole('button', { name: /^Start/ }).click()
  await page.getByRole('button', { name: 'Close' }).click()
  await expect(page).toHaveURL('/plan')
  await expect.poll(() => sosUses(page)).toHaveLength(2)
  expect((await sosUses(page))[1]).toMatchObject({ ratingBefore: null, ratingAfter: null, openedFrom: 'plan' })
  expect(errors).toEqual([])
})

test('an SOS use that could not be sent follows on the next visit', async ({ page }) => {
  await newUser(page)
  await page.goto('/')
  await page.route('**/api/sos/uses', (route) => route.fulfill({ status: 503 }))
  await page.getByRole('link', { name: /^SOS/ }).click()
  await page.getByRole('button', { name: /^Start/ }).click()
  await page.getByRole('button', { name: 'Stop here' }).click()
  await page.getByRole('button', { name: 'Go back' }).click()
  await page.waitForTimeout(300)
  expect(await sosUses(page)).toEqual([])
  await page.unroute('**/api/sos/uses')
  await page.reload()
  await expect.poll(() => sosUses(page)).toHaveLength(1)
  await page.reload()
  await expect(page.getByRole('heading', { name: 'How is today?' })).toBeVisible()
  expect(await sosUses(page)).toHaveLength(1)
})

test('help shows who to talk to and is on record once', async ({ page }) => {
  const errors = watchForErrors(page)
  await newUser(page)
  const opened = async () => JSON.stringify(await exported(page, 'safety_events')).match(/s4/gi)?.length ?? 0
  await page.goto('/history')
  await page.getByRole('link', { name: 'I need more help' }).filter({ visible: true }).click()
  await expect(page.getByRole('heading', { name: 'Talk to someone' })).toBeVisible()
  await expect(page.getByRole('link', { name: /999/ })).toHaveAttribute('href', 'tel:999')
  await expect.poll(opened).toBe(1)
  await page.goBack()
  await expect(page).toHaveURL('/history')
  // A reload of the help page itself is a second look.
  await page.goto('/help')
  await expect(page.getByRole('heading', { name: 'Talk to someone' })).toBeVisible()
  await expect.poll(opened).toBe(2)
  expect(errors).toEqual([])
})

test('help opened after the session has ended is on record once the same person signs in again', async ({ page }) => {
  const email = await newUser(page)
  await page.goto('/')
  await expect(page.getByRole('heading', { name: 'How is today?' })).toBeVisible()
  expect((await call(page, 'POST', '/api/auth/sign-out')).status()).toBe(204)
  const refused = page.waitForResponse('**/api/safety/help-opened')
  await page.getByRole('link', { name: 'I need more help' }).filter({ visible: true }).click()
  expect((await refused).status()).toBe(401)
  await page.goto('/')
  await expect(page).toHaveURL('/welcome')
  await signIn(page, email)
  await expect(page.getByRole('heading', { name: 'How is today?' })).toBeVisible()
  await expect.poll(async () => JSON.stringify(await exported(page, 'safety_events')).match(/s4/gi)?.length ?? 0).toBe(1)
  expect(await page.evaluate(() => localStorage.getItem('alice.help-opened'))).toBeNull()
})

test('signed out, SOS and help work and leave nothing behind', async ({ page }) => {
  const errors = watchForErrors(page)
  const sent: string[] = []
  page.on('request', (request) => request.method() === 'POST' && sent.push(request.url()))
  await page.goto('/')
  await page.getByRole('link', { name: 'I need more help' }).click()
  await expect(page.getByRole('link', { name: /999/ })).toBeVisible()
  await page.getByRole('dialog').getByRole('link', { name: /^SOS/ }).click()
  await page.getByRole('button', { name: /^Start/ }).click()
  await page.getByRole('button', { name: 'Stop here' }).click()
  await page.getByRole('button', { name: 'Go back' }).click()
  await expect(page).toHaveURL('/welcome')
  expect(sent).toEqual([])
  expect(await page.evaluate(() => Object.keys(localStorage))).toEqual([])
  expect(errors).toEqual([])
})

test.describe('with the stored app', () => {
  withConnection.use({ serviceWorkers: 'allow' })

  withConnection('help and SOS open with no network, and what they noted follows later', async ({ page, connection }) => {
    await newUser(page)
    await page.goto('/')
    await page.evaluate(() => navigator.serviceWorker.ready)
    await page.reload()
    await expect(page.getByRole('heading', { name: 'How is today?' })).toBeVisible()
    await connection.cut()
    await page.goto('/help')
    await expect(page.getByRole('link', { name: /999/ })).toBeVisible()
    await page.goto('/sos')
    await page.getByRole('button', { name: /^Start/ }).click()
    await page.getByRole('button', { name: 'Stop here' }).click()
    await connection.restore()
    await page.goto('/')
    await expect.poll(() => sosUses(page)).toHaveLength(1)
    expect(JSON.stringify(await exported(page, 'safety_events'))).toMatch(/s4/i)
  })
})
