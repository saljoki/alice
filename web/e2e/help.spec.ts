import { AxeBuilder } from '@axe-core/playwright'
import { expect, test } from '@playwright/test'
import { test as withConnection } from './connection.ts'
import { expectFitsNarrowPhone, open } from './support.ts'

const help = { name: 'I need more help' }

test('help opens on top of a screen, is logged, and closing returns to it', async ({ page }) => {
  await open(page, 'home', '/history')
  const logged = page.waitForRequest('**/api/safety/help-opened')
  await page.getByRole('link', help).filter({ visible: true }).click()
  await expect(page.getByRole('heading', { name: 'Talk to someone' })).toBeFocused()
  expect((await logged).postDataJSON()).toMatchObject({ screen: 'history' })
  await expect(page.getByRole('link', { name: 'Call 116 123' })).toHaveAttribute('href', 'tel:116123')
  await expect(page.getByRole('link', { name: 'Text SHOUT to 85258' })).toHaveAttribute('href', 'sms:85258?&body=SHOUT')
  const { violations } = await new AxeBuilder({ page }).analyze()
  expect(violations.map(({ id, nodes }) => [id, nodes.map((node) => node.target)])).toEqual([])
  await expectFitsNarrowPhone(page)
  await page.getByRole('button', { name: 'Close' }).click()
  await expect(page).toHaveURL('/history')
  await expect(page.getByRole('dialog')).toHaveCount(0)
})

test('the screen below keeps what someone entered', async ({ page }) => {
  await open(page, 'home', '/kit')
  await page.getByLabel('Your notes').fill('Half a thought')
  await page.getByRole('link', help).filter({ visible: true }).click()
  await page.getByRole('dialog').getByRole('link', { name: /^SOS/ }).click()
  await expect(page.getByRole('heading', { name: 'Take a moment' })).toBeVisible()
  await page.keyboard.press('Escape')
  await expect(page).toHaveURL('/kit')
  await expect(page.getByLabel('Your notes')).toHaveValue('Half a thought')
})

test('a safety notice shows help, continues to the next screen, and is not logged a second time', async ({ page }) => {
  let calls = 0
  await page.route('**/api/safety/help-opened', (route) => {
    calls++
    return route.fulfill({ status: 204 })
  })
  await open(page, 'home', '/kit')
  await page.getByRole('button', { name: 'Act on a safety notice' }).click()
  await expect(page.getByRole('heading', { name: 'Talk to someone' })).toBeFocused()
  await page.getByRole('button', { name: 'Continue' }).click()
  await expect(page).toHaveURL('/plan')
  await expect(page.getByRole('dialog')).toHaveCount(0)
  expect(calls).toBe(0)
})

test('help works when logging it fails', async ({ page }) => {
  await page.route('**/api/safety/**', (route) => route.abort())
  await open(page, 'home')
  await page.getByRole('link', help).filter({ visible: true }).click()
  await expect(page.getByRole('link', { name: 'Call 999' })).toBeVisible()
})

test('help works signed out and logs nothing', async ({ page }) => {
  let calls = 0
  await page.route('**/api/safety/help-opened', (route) => {
    calls++
    return route.abort()
  })
  await open(page, 'signed-out')
  await page.getByRole('link', help).filter({ visible: true }).click()
  await expect(page.getByRole('link', { name: 'Call 999' })).toBeVisible()
  await open(page, 'signed-out', '/help')
  await expect(page.getByRole('link', { name: 'Call 999' })).toBeVisible()
  await page.waitForLoadState('networkidle')
  expect(calls).toBe(0)
})

test.describe('with no network', () => {
  withConnection.use({ serviceWorkers: 'allow' })

  withConnection('help opens from the stored app, and the log follows later', async ({ page, connection }) => {
    await open(page, 'home')
    await page.evaluate(() => navigator.serviceWorker.ready)
    await expect.poll(() => page.evaluate(() => navigator.serviceWorker.controller !== null)).toBe(true)
    await connection.cut()
    await page.goto('/help')
    await expect(page.getByRole('link', { name: 'Call 999' })).toBeVisible()
    await page.goto('/')
    await expect(page.getByRole('alert')).toContainText('offline')
    await page.getByRole('link', help).filter({ visible: true }).click()
    await expect(page.getByRole('link', { name: 'Call 116 123' })).toBeVisible()

    const logged = page.waitForRequest('**/api/safety/help-opened')
    await connection.restore()
    await page.goto('/')
    expect((await logged).postDataJSON()).toHaveProperty('openedAt')
  })
})
