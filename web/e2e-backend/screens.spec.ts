import { expect, type Page, test } from '@playwright/test'
import { expectFitsNarrowPhone, expectGoodDialog, expectNoViolations } from '../e2e/support.ts'
import type { AllocationState, Me, Week } from '../src/api/types.ts'
import { answerAll, call } from './api.ts'
import { join, watchForErrors } from './support.ts'

async function visit(page: Page, path: string): Promise<void> {
  await page.goto(path)
  await expect(page.getByRole('heading', { level: 1 })).toBeVisible()
  await page.waitForLoadState('networkidle')
}

/** On a phone and on a large screen, in both themes. */
async function expectGoodEverywhere(page: Page): Promise<void> {
  for (const [width, colorScheme] of [[390, 'light'], [1280, 'dark']] as const) {
    await page.setViewportSize({ width, height: 844 })
    await page.emulateMedia({ colorScheme })
    // The change of colours is animated. Half way through, nothing has enough contrast.
    await page.waitForFunction(() => document.getAnimations().length === 0)
    await expectNoViolations(page)
  }
  await expectFitsNarrowPhone(page)
}

test('every screen is accessible and fits, with what the real backend sends', async ({ page }) => {
  test.setTimeout(300_000)
  const errors = watchForErrors(page)
  for (const path of ['/welcome', '/join', '/sign-in', '/help', '/sos', '/privacy']) {
    await visit(page, path)
    await expectGoodEverywhere(page)
  }
  await join(page)
  for (const path of ['/questionnaires', '/questionnaires/active_days']) {
    await visit(page, path)
    await expectGoodEverywhere(page)
  }
  await answerAll(page)
  await visit(page, '/your-plan')
  await expectGoodEverywhere(page)
  const { offer } = await call<AllocationState>(page, 'GET', '/api/allocation')
  await call(page, 'POST', `/api/allocation/offers/${offer?.id}/accept`, {})

  const { today } = await call<Me>(page, 'GET', '/api/me')
  const recordedAt = await call<string>(page, 'GET', '/local/time')
  await call(page, 'PUT', `/api/checkins/${today}`, { stress: 4, mood: 6, recordedAt })
  const week = await call<Week>(page, 'GET', '/api/plan/week')
  const slots = week.status === 'active' ? week.slots : []
  const done = { completionId: crypto.randomUUID(), durationSeconds: 600, stoppedEarly: false }
  await call(page, 'POST', `/api/plan/slots/${slots[0]?.id}/complete`, done)
  const screens = ['/', '/plan', `/plan/${slots[1]?.id}/session`, `/plan/${slots[1]?.id}/swap`, '/history']
  for (const path of [...screens, '/settings', '/settings/plan', '/settings/account', '/settings/privacy', '/no-such-page']) {
    await visit(page, path)
    await expectGoodEverywhere(page)
  }
  await visit(page, '/plan')
  await page.getByRole('button', { name: /^Skip/ }).first().click()
  await expectGoodDialog(page)
  expect(errors).toEqual([])
})

test('the app arrives compressed, and stays on the device until it changes', async ({ request }) => {
  const page = await request.get('/')
  expect(page.headers()).toMatchObject({ 'cache-control': 'no-cache', 'content-language': 'en-GB' })
  const script = /src="(\/assets\/[^"]+\.js)"/.exec(await page.text())?.[1] ?? ''
  const { 'content-encoding': encoding, 'cache-control': kept } = (await request.get(script)).headers()
  expect(encoding).toBe('gzip')
  expect(kept).toContain('immutable')
  // An answer can hold something secret next to something a stranger chose (see application.yaml).
  expect((await request.get('/api/safety/resources')).headers()['content-encoding']).toBeUndefined()
})
