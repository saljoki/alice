import { expect, type Route, test } from '@playwright/test'
import type { Preset } from '../mock/state.ts'
import { expectFitsNarrowPhone, expectGoodScreen, open } from './support.ts'

/** Every screen, in a state in which it can be reached. */
const screens: [string, Preset][] = [
  ['/welcome', 'signed-out'],
  ['/join', 'signed-out'],
  ['/sign-in', 'signed-out'],
  ['/about-you', 'new'],
  ['/questionnaires', 'questionnaires'],
  ['/questionnaires/loneliness', 'questionnaires'],
  ['/your-plan', 'offer'],
  ['/locked', 'locked-health'],
  ['/locked', 'deletion'],
  ['/', 'home'],
  ['/plan', 'home'],
  ['/plan/any/swap', 'home'],
  ['/plan/any/session', 'home'],
  ['/history', 'home'],
  ['/programme', 'calm'],
  ['/programme', 'calm-left'],
  ['/programme', 'add-on'],
  ['/programme', 'add-on-offer'],
  ['/programme/sessions/W2-S2', 'calm'],
  ['/programme/sessions/W1-S4', 'calm'],
  ['/programme/sessions/AO-money-W4-S2', 'add-on-last'],
  ['/settings', 'home'],
  ['/settings/plan', 'home'],
  ['/settings/plan', 'calm'],
  ['/settings/account', 'home'],
  ['/settings/privacy', 'home'],
  ['/no-such-page', 'home'],
  ['/kit', 'home'],
]
for (const [path, preset] of screens) {
  test(`${path} as "${preset}" is accessible and fits`, async ({ page }) => {
    await open(page, preset, path)
    await expect(page).toHaveURL(path)
    await expectGoodScreen(page)
    await expectFitsNarrowPhone(page)
  })
}

const starts: [Preset, string][] = [
  ['signed-out', '/welcome'],
  ['new', '/about-you'],
  ['questionnaires', '/questionnaires'],
  ['offer', '/your-plan'],
  ['home', '/'],
  ['core-only', '/'],
  ['week-4', '/'],
  ['locked-service', '/locked'],
  ['deletion', '/locked'],
]
for (const [preset, path] of starts) {
  test(`someone in the state "${preset}" starts at ${path}`, async ({ page }) => {
    await open(page, preset, '/history')
    if (path !== '/') await expect(page).toHaveURL(path)
    await page.goto('/')
    await expect(page).toHaveURL(path)
  })
}

test('nothing is loaded from anywhere else', async ({ page, baseURL }) => {
  const elsewhere: string[] = []
  page.on('request', (request) => {
    if (!request.url().startsWith(baseURL ?? '') && !request.url().startsWith('data:')) elsewhere.push(request.url())
  })
  await open(page, 'home')
  await page.waitForLoadState('networkidle')
  expect(elsewhere).toEqual([])
})

test('a failing backend says so and offers another try', async ({ page }) => {
  await page.goto('/?mock=home&mock-fail=/me')
  await expect(page.getByRole('alert')).toContainText('Try again')
  await expect(page.getByRole('heading', { level: 1, name: 'Alice can’t open just now' })).toBeVisible()
  await expectGoodScreen(page)
  await expect(page.getByRole('link', { name: 'I need more help' }).filter({ visible: true })).toBeVisible()
  await page.context().addCookies([{ name: 'MOCK-FAIL', value: '', url: page.url() }])
  await page.getByRole('button', { name: 'Try again' }).click()
  await expect(page.getByRole('navigation', { name: 'Main' })).toBeVisible()
})

test('a page from before a new release loads the new one and carries on', async ({ page }) => {
  await open(page, 'home')
  let gone = 0
  await page.route(/\/assets\/screens-.*\.js$/, async (route) => {
    if (gone++ === 0) await route.fulfill({ status: 404 })
    else await route.continue()
  })
  await page.getByRole('link', { name: 'Settings' }).click()
  await expect(page.getByRole('heading', { level: 1, name: 'Settings' })).toBeVisible()
  expect(gone).toBeGreaterThan(1)
})

const settingsFile = /\/assets\/screens-.*\.js$/

test('a screen that takes long to load says so at once', async ({ page }) => {
  await open(page, 'home')
  const held: Route[] = []
  await page.route(settingsFile, (route) => void held.push(route))
  await page.getByRole('link', { name: 'Settings' }).click()
  await expect(page.getByRole('main')).toHaveText('Loading')
  await expect(page.getByRole('link', { name: 'Settings' })).toHaveAttribute('aria-current', 'page')
  // The screen can say so before the request has reached this test.
  await expect.poll(() => held.length).toBeGreaterThan(0)
  for (const route of held) await route.continue()
  await expect(page.getByRole('heading', { level: 1, name: 'Settings' })).toBeFocused()
})

test('a screen that can’t be loaded leaves the rest of the app working (D-39)', async ({ page, context }) => {
  await open(page, 'home')
  await page.waitForLoadState('networkidle')
  await context.setOffline(true)
  await page.getByRole('link', { name: 'Settings' }).click()
  await expect(page.getByRole('heading', { level: 1, name: 'This page can’t open just now' })).toBeFocused()
  await expect(page.getByRole('alert')).toContainText('You seem to be offline')
  await expectGoodScreen(page)
  await page.getByRole('link', { name: /^SOS/ }).filter({ visible: true }).click()
  await expect(page.getByRole('heading', { name: 'Take a moment' })).toBeVisible()
  await page.getByRole('button', { name: 'Close' }).click()
  await context.setOffline(false)
  await page.getByRole('button', { name: 'Try again' }).click()
  await expect(page.getByRole('heading', { level: 1, name: 'Settings' })).toBeFocused()
})

test('when files of an older release are gone, the app starts again on the screen that was asked for', async ({ page }) => {
  await open(page, 'home')
  // Not with "times: 1": Playwright then stops intercepting at the moment the app asks the server, and that request can hang.
  let gone = true
  await page.route(settingsFile, (route) => {
    const answer = gone ? route.fulfill({ status: 404 }) : route.continue()
    gone = false
    return answer
  })
  await page.getByRole('link', { name: 'Settings' }).click()
  await expect(page.getByRole('heading', { level: 1, name: 'Settings' })).toBeFocused()
  expect(await page.evaluate(() => performance.getEntriesByType('navigation').map((entry) => (entry as PerformanceNavigationTiming).type))).toEqual(['reload'])
})

test('a screen that fails to load interrupts nobody who has moved on', async ({ page }) => {
  await open(page, 'home')
  const held: Route[] = []
  await page.route(settingsFile, (route) => void held.push(route))
  await page.getByRole('link', { name: 'Settings' }).click()
  await expect.poll(() => held.length).toBeGreaterThan(0)
  await page.getByRole('link', { name: /^SOS/ }).filter({ visible: true }).click()
  await page.getByRole('button', { name: /^Start/ }).click()
  for (const route of held) await route.fulfill({ status: 404 })
  await page.waitForTimeout(1000)
  await expect(page.getByRole('button', { name: 'Stop here' })).toBeVisible()
})

for (const [name, title] of [['I need more help', 'Talk to someone'], ['SOS breathing exercises', 'Take a moment']] as const) {
  for (const by of ['mouse', 'finger'] as const) {
    test(`a press on “${name}” counts once when the screen changes under the ${by}`, async ({ page, browserName, hasTouch }) => {
      test.skip(by === 'finger' && (browserName !== 'chromium' || !hasTouch), 'Playwright can hold a finger down only in Chromium')
      const held: Route[] = []
      await page.route('**/api/allocation', (route) => void held.push(route))
      await page.goto('/?mock=home')
      await expect.poll(() => held.length).toBeGreaterThan(0)
      const { x, y, width, height } = (await page.getByRole('link', { name }).filter({ visible: true }).boundingBox())!
      const place = { x: x + width / 2, y: y + height / 2 }
      const finger = by === 'finger' ? await page.context().newCDPSession(page) : null
      await page.mouse.move(place.x, place.y)
      await (finger ? finger.send('Input.dispatchTouchEvent', { type: 'touchStart', touchPoints: [place] }) : page.mouse.down())
      for (const route of held) await route.continue()
      await expect(page.getByRole('navigation', { name: 'Main' })).toBeVisible()
      await (finger ? finger.send('Input.dispatchTouchEvent', { type: 'touchEnd', touchPoints: [] }) : page.mouse.up())
      await expect(page.getByRole('heading', { level: 1, name: title })).toBeVisible()
      await page.getByRole('button', { name: 'Close' }).click()
      await expect(page).toHaveURL('/')
    })
  }
}

test('at 400% zoom the navigation doesn’t cover the page', async ({ page }) => {
  await page.setViewportSize({ width: 320, height: 200 })
  await open(page, 'home', '/history')
  await expect(page.getByRole('navigation', { name: 'Main' })).not.toBeInViewport()
})

test('the side of a large screen goes all the way down a long page', async ({ page }) => {
  await page.setViewportSize({ width: 1280, height: 500 })
  await open(page, 'offer', '/your-plan')
  const heights = () => page.evaluate(() => [document.querySelector('.focus-scene')?.clientHeight, document.documentElement.scrollHeight])
  const [scene, all] = await heights()
  expect(all).toBeGreaterThan(500)
  expect(scene).toBe(all)
})

test('the session ending elsewhere leads back to the start', async ({ page }) => {
  await open(page, 'home')
  await page.context().clearCookies({ name: 'MOCK' })
  await page.getByRole('link', { name: 'History' }).click()
  await expect(page).toHaveURL('/welcome')
})

test('a keyboard user can skip the navigation, and focus follows the screen', async ({ page }) => {
  await open(page, 'home')
  await page.keyboard.press('Tab')
  await expect(page.getByRole('link', { name: 'Skip to the main content' })).toBeFocused()
  await page.getByRole('link', { name: 'Settings' }).click()
  await expect(page.getByRole('heading', { level: 1, name: 'Settings' })).toBeFocused()
  await expect(page).toHaveTitle('Settings | Alice')
})

test('a page that breaks still has help on it', async ({ page }) => {
  await page.route('**/api/assessments/due', (route) => route.fulfill({ json: { occasion: 'onboarding', next: 'pss10' } }))
  await open(page, 'questionnaires', '/questionnaires')
  await expect(page.getByRole('heading', { name: 'This page got stuck' })).toBeVisible()
  await expectGoodScreen(page)
  await page.getByRole('link', { name: 'I need more help' }).click()
  await expect(page.getByRole('link', { name: 'Call 999' })).toBeVisible()
})
