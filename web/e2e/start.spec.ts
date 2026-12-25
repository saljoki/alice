import { expect, type Page, type Route, test } from '@playwright/test'
import { open } from './support.ts'

/** What the start asks for, all at once, as soon as someone is known to be signed in. */
const asked = ['/api/me', '/api/assessments/due', '/api/allocation']

/** Notes every heading and every error that was on the page, however briefly. */
const watchScreens = async (page: Page) => {
  await page.addInitScript(() => {
    const seen: string[] = []
    Object.assign(window, { seen })
    new MutationObserver(() => {
      for (const { textContent } of document.querySelectorAll('h1, [role=alert]')) {
        if (textContent && !seen.includes(textContent)) seen.push(textContent)
      }
    }).observe(document, { subtree: true, childList: true })
  })
  return () => page.evaluate(() => (window as unknown as { seen: string[] }).seen)
}

/** Holds these answers back, and then lets them go in this order. */
const answerInOrder = async (page: Page, ...order: string[]) => {
  const waiting = new Map<string, Route>()
  const counts: Record<string, number> = {}
  await page.route((url) => asked.includes(url.pathname), async (route) => {
    const { pathname } = new URL(route.request().url())
    counts[pathname] = (counts[pathname] ?? 0) + 1
    if (counts[pathname] > 1) return route.continue()
    waiting.set(pathname, route)
    // Nothing is answered before everything has been asked: one after the other would wait here for ever.
    if (waiting.size < asked.length) return
    for (const path of order) {
      const answered = page.waitForResponse((response) => new URL(response.url()).pathname === path)
      await waiting.get(path)!.continue()
      await (await answered).finished()
    }
  })
  return counts
}

const [me, due, allocation] = asked as [string, string, string]
const orders = [
  [me, due, allocation],
  [allocation, due, me],
]

test('someone signed out sees the welcome page and nothing else, and nothing is refused', async ({ page }) => {
  const screens = await watchScreens(page)
  const refused: string[] = []
  page.on('response', (response) => void (response.status() >= 400 && refused.push(response.url())))
  await open(page, 'signed-out')
  await expect(page).toHaveURL('/welcome')
  await page.waitForLoadState('networkidle')
  expect(await screens()).toHaveLength(1)
  expect(refused).toEqual([])
})

for (const order of orders) {
  const first = order[0] === me ? 'who it is first' : 'who it is last'

  test(`the app starts with all its questions at once, ${first}`, async ({ page }) => {
    const screens = await watchScreens(page)
    await answerInOrder(page, ...order)
    await open(page, 'home', '/history')
    await expect(page.getByRole('heading', { level: 1, name: 'History' })).toBeVisible()
    expect(await screens()).toHaveLength(1)
  })

  test(`someone locked sees that and nothing else, ${first}`, async ({ page }) => {
    const screens = await watchScreens(page)
    const counts = await answerInOrder(page, ...order)
    await open(page, 'locked-service')
    await expect(page).toHaveURL('/locked')
    await page.waitForLoadState('networkidle')
    expect(await screens()).toEqual(['Alice is paused'])
    // Every refusal asks once more why. More would be a loop.
    expect(counts[due]).toBe(1)
    expect(counts[allocation]).toBe(1)
    expect(counts[me]).toBeLessThanOrEqual(3)

    await page.getByText('Use of my data to run Alice').click()
    await page.getByRole('button', { name: 'Agree and carry on' }).click()
    await expect(page.getByRole('heading', { name: 'How is today?' })).toBeVisible()
    expect(await screens()).toHaveLength(2)
  })
}

test('one more try is enough after everything has failed', async ({ page }) => {
  await page.route('**/api/**', (route) => route.fulfill({ status: 500 }))
  await open(page, 'home', '/history')
  await expect(page.getByRole('heading', { name: 'Alice can’t open just now' })).toBeVisible()
  await page.unroute('**/api/**')
  await page.getByRole('button', { name: 'Try again' }).click()
  await expect(page.getByRole('heading', { level: 1, name: 'History' })).toBeVisible()
})

for (const [preset, path] of [['signed-out', '/welcome'], ['questionnaires', '/questionnaires'], ['locked-service', '/locked'], ['home', '/']] as const) {
  test(`help and SOS are there at every moment of the start, on the way to ${path}`, async ({ page }) => {
    await page.addInitScript(() => {
      const counts: number[] = []
      Object.assign(window, { counts })
      new MutationObserver(() => {
        const count = document.querySelectorAll('.help-control, .sos-control').length
        if (count > 0 || counts.length > 0) counts.push(count)
      }).observe(document, { subtree: true, childList: true })
    })
    await open(page, preset)
    await expect(page).toHaveURL(path)
    expect(await page.evaluate(() => Math.min(...(window as unknown as { counts: number[] }).counts))).toBeGreaterThan(0)
  })
}
