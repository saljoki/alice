import { expect, type Page, type Route, test } from '@playwright/test'
import { offer as newOffer } from '../mock/state.ts'
import type { AllocationState, Offer, Programmes } from '../src/api/types.ts'
import { expectFitsNarrowPhone, expectGoodScreen, open } from './support.ts'

const decision = (page: Page) => page.waitForRequest((request) => /\/allocation\/offers\/[^/]+\/(accept|decline)$/.test(request.url()))

// A route that is still answering when a test ends would fail that test.
test.afterEach(({ page }) => page.unrouteAll({ behavior: 'ignoreErrors' }))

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

test('what is offered stands on the same line as its name', async ({ page }) => {
  await page.setViewportSize({ width: 1280, height: 860 })
  await open(page, 'offer', '/your-plan')
  const middle = async (name: string) => {
    const box = await page.locator('.offer-fact').first().getByText(name, { exact: true }).boundingBox()
    return box ? box.y + box.height / 2 : NaN
  }
  expect(Math.abs((await middle('Focus')) - (await middle('Move')))).toBeLessThan(1)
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

test('the Calm Programme can be swapped for a flexible week', async ({ page }) => {
  await open(page, 'offer-calm', '/your-plan')
  await expect(page.getByRole('heading', { name: 'The Calm Programme' })).toBeVisible()
  await expectGoodScreen(page)
  await expectFitsNarrowPhone(page)
  const sent = decision(page)
  await page.getByRole('button', { name: 'Choose a flexible week instead' }).click()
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
  }, { times: 1 })
  await open(page, 'reoffer', '/your-plan')
  await page.getByRole('button', { name: 'Change the focus' }).click()
  await page.getByRole('button', { name: 'Use this focus' }).click()
  await expect(page.getByRole('heading', { name: 'Why this plan' })).toBeVisible()
  const sent = decision(page)
  await page.getByRole('button', { name: 'Change to this plan' }).click()
  expect((await sent).postDataJSON()).toEqual({})
})

const reoffered = (page: Page, offered: Partial<Offer>) =>
  page.route('**/api/allocation', async (route) => {
    const response = await route.fetch()
    const { current } = (await response.json()) as AllocationState
    await route.fulfill({ response, json: { offer: { ...newOffer('reassessment'), ...offered }, current } })
  })

test('halfway through the programme, finishing it comes first', async ({ page }) => {
  await reoffered(page, { plan: 'flexible' })
  await open(page, 'calm', '/your-plan')
  await expect(page.getByText('your place in the programme is kept')).toBeVisible()
  await expect(page.locator('.offer-actions').getByRole('button')).toHaveText(['Finish the programme first', 'Change to this plan'])
  await expectGoodScreen(page)
  const sent = decision(page)
  await page.getByRole('button', { name: 'Finish the programme first' }).click()
  expect((await sent).url()).toContain('/decline')
})

test('someone who may have finished the programme sees no button until that is known', async ({ page }) => {
  await reoffered(page, { plan: 'flexible' })
  const held: Route[] = []
  await page.route('**/api/programmes', (route) => void held.push(route))
  await open(page, 'calm', '/your-plan')
  await expect(page.getByRole('status')).toHaveText('Loading')
  await expect(page.locator('.offer-actions')).toHaveCount(0)
  const { calm, ...others } = (await (await held[0]!.fetch()).json()) as Programmes
  await held[0]!.fulfill({ json: { ...others, calm: { ...calm, status: 'finished' } } })
  await expect(page.locator('.offer-actions').getByRole('button')).toHaveText(['Change to this plan', 'Keep my plan as it is'])
})

test('when nobody can say how far the programme got, staying comes first and promises nothing', async ({ page }) => {
  await reoffered(page, { plan: 'flexible' })
  await page.route('**/api/programmes', (route) => route.fulfill({ status: 500 }))
  await open(page, 'calm', '/your-plan')
  await expect(page.locator('.offer-actions').getByRole('button')).toHaveText(['Keep my plan as it is', 'Change to this plan'])
  await expect(page.getByText('your place in the programme is kept')).toHaveCount(0)
})

test('someone on a flexible week can take the Calm Programme or keep the week', async ({ page }) => {
  await reoffered(page, { plan: 'calm', calm: { pace: 'standard' } })
  await open(page, 'reoffer', '/your-plan')
  await expect(page.locator('.offer-actions').getByRole('button')).toHaveText(['Change to this plan', 'Keep my plan as it is'])
})
