import { AxeBuilder } from '@axe-core/playwright'
import { expect, type Page } from '@playwright/test'
import type { Preset } from '../mock/state.ts'

const wcag = ['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa', 'wcag22aa', 'best-practice']

/** Opens a path in a given state of the mock API and waits for the screen. */
export async function open(page: Page, preset: Preset, path = '/'): Promise<void> {
  await page.goto(`${path}?mock=${preset}`)
  await expect(page.getByRole('heading', { level: 1 })).toBeAttached()
}

/** The session ends in another window. Each answer of the mock API brings the session back, so none may be on its way. */
export async function endSession(page: Page): Promise<void> {
  await page.waitForLoadState('networkidle')
  await page.context().clearCookies({ name: 'MOCK' })
}

/** WCAG 2.2 AA as far as a machine can tell. */
export async function expectNoViolations(page: Page): Promise<void> {
  // On a tall window the bar at the bottom covers nothing, which would look like a target that is too small.
  const size = page.viewportSize()
  if (size) await page.setViewportSize({ width: size.width, height: 6000 })
  const { violations } = await new AxeBuilder({ page }).withTags(wcag).analyze()
  expect(violations.map(({ id, nodes }) => ({ id, where: nodes.map((node) => node.target.join(' ')) }))).toEqual([])
  if (size) await page.setViewportSize(size)
}

/** An open question on top of a screen. */
export async function expectGoodDialog(page: Page): Promise<void> {
  await expect(page.getByRole('dialog')).toHaveCount(1)
  const { violations } = await new AxeBuilder({ page }).include('dialog').withTags(wcag).analyze()
  expect(violations.map(({ id, nodes }) => ({ id, where: nodes.map((node) => node.target.join(' ')) }))).toEqual([])
}

/** What every screen owes everyone: no violations, and help within reach (D-39). */
export async function expectGoodScreen(page: Page): Promise<void> {
  await expect(page.getByRole('heading', { level: 1 })).toHaveCount(1)
  await expect(page.getByRole('link', { name: 'I need more help' }).filter({ visible: true })).toHaveCount(1)
  await expect(page.getByRole('link', { name: /^SOS/ }).filter({ visible: true })).toHaveCount(1)
  await expectNoViolations(page)
}

/**
 * Fills in a field of a screen that has just opened. The heading takes the focus a moment after the screen has appeared.
 * If that happens while a test is filling in, the text gets lost.
 */
export async function fillInNext(page: Page, label: string, text: string): Promise<void> {
  await expect(page.getByLabel(label)).toBeVisible()
  await expect(page.locator('main :focus')).toBeAttached()
  await page.getByLabel(label).fill(text)
}

/** Nothing may be cut off or need sideways scrolling on the narrowest phone. */
export async function expectFitsNarrowPhone(page: Page): Promise<void> {
  await page.setViewportSize({ width: 320, height: 640 })
  const overflow = await page.evaluate(() => document.documentElement.scrollWidth - document.documentElement.clientWidth)
  expect(overflow).toBe(0)
}

/** Stops the clock that `page.clock.install()` took over, so that `runFor` and `fastForward` are exact. */
export async function freezeClock(page: Page): Promise<void> {
  await page.clock.pauseAt((await page.evaluate(() => Date.now())) + 2000)
}
