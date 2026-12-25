import { expect, type Page, test } from '@playwright/test'
import type { AllocationState } from '../src/api/types.ts'
import { expectFitsNarrowPhone, expectGoodScreen, open } from './support.ts'

const decision = (page: Page) => page.waitForRequest((request) => /\/allocation\/offers\/[^/]+\/(accept|decline)$/.test(request.url()))

test('the first plan can be accepted as it is', async ({ page }) => {
  await open(page, 'offer', '/your-plan')
  await expect(page.getByRole('heading', { name: 'Your style' })).toBeVisible()
  await expectGoodScreen(page)
  await expectFitsNarrowPhone(page)
  const sent = decision(page)
  await page.getByRole('button', { name: 'Start this plan' }).click()
  expect((await sent).postDataJSON()).toEqual({})
  await expect(page).toHaveURL('/')
})

test('the focus can be changed first, with the keyboard too', async ({ page }) => {
  await open(page, 'offer', '/your-plan')
  await page.getByRole('button', { name: 'Change the focus' }).press('Enter')
  await expect(page.getByRole('group', { name: 'What would you like to focus on?' })).toBeVisible()
  await expectGoodScreen(page)
  await expectFitsNarrowPhone(page)
  await expect(page.getByRole('radio', { checked: true })).toBeFocused()
  await page.keyboard.press('ArrowDown')
  await page.keyboard.press('ArrowDown')
  await page.getByRole('button', { name: 'Use this focus' }).click()
  await expect(page.getByRole('heading', { name: 'A plan to start with' })).toBeFocused()
  await expect(page.getByText('You chose this focus yourself.')).toBeVisible()
  const sent = decision(page)
  await page.getByRole('button', { name: 'Start this plan' }).click()
  expect((await sent).postDataJSON()).toEqual({ focusAreas: ['move', 'connect'] })
  await expect(page).toHaveURL('/')
})

test('the plan can be declined, and the rest of Alice stays (D-54)', async ({ page }) => {
  await open(page, 'offer', '/your-plan')
  await page.getByRole('button', { name: 'Not now' }).click()
  await expect(page).toHaveURL('/')
  await expect(page.getByRole('navigation', { name: 'Main' })).toBeVisible()
})

test('a choice that can’t be saved is kept for another try', async ({ page }) => {
  await open(page, 'offer', '/your-plan')
  await page.route('**/accept', (route) => route.abort(), { times: 1 })
  await page.getByRole('button', { name: 'Start this plan' }).click()
  await expect(page.getByRole('alert')).toContainText('offline')
  await page.getByRole('button', { name: 'Start this plan' }).click()
  await expect(page).toHaveURL('/')
})

test('the Calm Programme can be swapped for a flexible plan', async ({ page }) => {
  await open(page, 'offer-calm', '/your-plan')
  await expect(page.getByRole('heading', { name: 'The Calm Programme' })).toBeVisible()
  await expectGoodScreen(page)
  await expectFitsNarrowPhone(page)
  const sent = decision(page)
  await page.getByRole('button', { name: 'Choose a flexible plan instead' }).click()
  expect((await sent).postDataJSON()).toEqual({ plan: 'flexible' })
  await expect(page).toHaveURL('/')
})

test('after a reassessment the plan only changes with a yes', async ({ page }) => {
  await open(page, 'reoffer', '/your-plan')
  await expectGoodScreen(page)
  const sent = decision(page)
  await page.getByRole('button', { name: 'Keep my plan as it is' }).click()
  expect((await sent).url()).toContain('/decline')
  await expect(page).toHaveURL('/')
  await page.goto('/your-plan')
  await expect(page.getByText('no new plan to look at')).toBeVisible()
  await expectGoodScreen(page)
})

test('someone who declined every plan so far is offered one, not a change (D-54)', async ({ page }) => {
  await page.route('**/api/allocation', async (route) => {
    const response = await route.fetch()
    const { offer, current } = (await response.json()) as AllocationState
    await route.fulfill({ response, json: { offer, current: { ...current, plan: 'core_only' } } })
  })
  await open(page, 'reoffer', '/your-plan')
  await expect(page.getByRole('heading', { level: 1, name: 'Here’s what may suit you' })).toBeVisible()
  await expect(page.getByText('Until now')).toHaveCount(0)
  await expect(page.getByRole('button', { name: 'Start this plan' })).toBeVisible()
  await expect(page.getByRole('button', { name: 'Not now' })).toBeVisible()
})

test('choosing the suggested focus again changes nothing', async ({ page }) => {
  await page.route('**/api/allocation', async (route) => {
    const response = await route.fetch()
    const { offer, current } = (await response.json()) as AllocationState
    await route.fulfill({ response, json: { offer: offer && { ...offer, focusAreas: ['connect', 'move'] }, current } })
  })
  await open(page, 'reoffer', '/your-plan')
  await page.getByRole('button', { name: 'Change the focus' }).click()
  await page.getByRole('button', { name: 'Use this focus' }).click()
  await expect(page.getByRole('heading', { name: 'Why this plan' })).toBeVisible()
  const sent = decision(page)
  await page.getByRole('button', { name: 'Change to this plan' }).click()
  expect((await sent).postDataJSON()).toEqual({})
})
