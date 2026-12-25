import { expect, type Locator, type Page, type Route, test } from '@playwright/test'
import { open } from './support.ts'

const controls = [
  ['I need more help', 'Talk to someone'],
  ['SOS breathing exercises', 'Take a moment'],
] as const

const control = (page: Page, name: string): Locator => page.getByRole('link', { name }).filter({ visible: true })

const middleOf = async (target: Locator) => {
  const { x, y, width, height } = (await target.boundingBox())!
  return { x: x + width / 2, y: y + height / 2 }
}

/** One press on Close is enough, and the focus is where the user was. */
async function expectOneCloses(page: Page, title: string, focus: Locator): Promise<void> {
  await expect(page.getByRole('heading', { level: 1, name: title })).toBeFocused()
  await page.getByRole('button', { name: 'Close' }).click()
  await expect(page.getByRole('dialog')).toHaveCount(0)
  await expect(focus).toBeFocused()
}

for (const [name, title] of controls) {
  test(`“${name}” pressed twice opens once`, async ({ page, hasTouch }) => {
    await open(page, 'home', '/history')
    const ways: Record<string, () => Promise<void>> = {
      mouse: async () => {
        const { x, y } = await middleOf(control(page, name))
        await page.mouse.dblclick(x, y)
      },
      keyboard: async () => {
        await control(page, name).focus()
        await page.keyboard.press('Enter')
        await page.keyboard.press('Enter')
      },
      ...(hasTouch
        ? {
            finger: async () => {
              const { x, y } = await middleOf(control(page, name))
              await page.touchscreen.tap(x, y)
              await page.touchscreen.tap(x, y)
            },
          }
        : {}),
    }
    for (const [way, press] of Object.entries(ways)) {
      await test.step(way, async () => {
        const before = await page.evaluate(() => history.length)
        await press()
        // Both presses have had their effect by then.
        await page.waitForTimeout(300)
        await expect(page.getByRole('dialog')).toHaveCount(1)
        // The second press may have landed on the screen that had just opened, and taken the focus from the heading.
        await page.getByRole('button', { name: 'Close' }).click()
        await expect(page.getByRole('dialog')).toHaveCount(0)
        await expect(page).toHaveURL('/history')
        await expect(control(page, name)).toBeFocused()
        expect(await page.evaluate(() => history.length)).toBe(before + (way === 'mouse' ? 1 : 0))
      })
    }
  })

  test(`“${name}” opened while the app starts gives the focus to the screen that has loaded meanwhile`, async ({ page }) => {
    await page.goto('/history?mock=home&mock-delay=500')
    await control(page, name).click()
    await expect(page.getByRole('heading', { level: 1, name: 'History', includeHidden: true })).toBeAttached()
    await expectOneCloses(page, title, page.getByRole('heading', { level: 1, name: 'History' }))
  })
}

test('a click without a press still works after a press that was kept', async ({ page }) => {
  await page.goto('/history?mock=home&mock-delay=500')
  const { x, y } = await middleOf(control(page, 'I need more help'))
  await page.mouse.move(x, y)
  await page.mouse.down()
  await expect(page.getByRole('heading', { level: 1, name: 'History' })).toBeVisible()
  await page.mouse.up()
  await expect(page.getByRole('heading', { level: 1, name: 'Talk to someone' })).toBeFocused()
  await page.waitForTimeout(600)
  // As from a screen reader or from voice control: the pointer isn't involved.
  await page.getByRole('button', { name: 'Close' }).dispatchEvent('click', { detail: 1 })
  await expect(page.getByRole('dialog')).toHaveCount(0)
  await expect(control(page, 'I need more help')).toBeFocused()
})

test('help that someone opened stays as it is when a safety check wants to show it too', async ({ page }) => {
  await open(page, 'distress')
  const held: Route[] = []
  await page.route('**/api/checkins/*', (route) => void held.push(route))
  for (const [label, value] of [['Stress', '10'], ['Mood', '0']] as const) await page.getByRole('slider', { name: label }).fill(value)
  await expect.poll(() => held.length).toBe(1)
  await control(page, 'I need more help').click()
  await expect(page.getByRole('heading', { level: 1, name: 'Talk to someone' })).toBeFocused()
  const answered = page.waitForResponse('**/api/checkins/*')
  await held[0]!.continue()
  expect(await (await answered).json()).toMatchObject({ safety: { display: 'screen' } })
  await page.waitForTimeout(300)
  await page.getByRole('button', { name: 'Close' }).click()
  await expect(page.getByRole('dialog')).toHaveCount(0)
  await expect(page).toHaveURL('/')
})

/** Each presses a button whose answer leads to another screen. The answer to `slow` takes a while. */
const movingOn: Record<string, { preset: Parameters<typeof open>[1]; path: string; slow: string; press: (page: Page) => Promise<void>; next: string }> = {
  'asking for a code': {
    preset: 'signed-out',
    path: '/sign-in',
    slow: '**/api/auth/code',
    press: async (page) => {
      await page.getByLabel('Email address').fill('known@example.com')
      await page.getByRole('button', { name: 'Send me a code' }).click()
    },
    next: 'Check your email',
  },
  'answering the safety question with No': {
    preset: 'last-question',
    path: '/questionnaires/safety_question',
    slow: '**/api/allocation',
    press: async (page) => {
      await page.getByRole('radio', { name: 'No' }).check({ force: true })
      await page.getByRole('button', { name: 'Continue' }).click()
    },
    next: 'Here’s what may suit you',
  },
  'accepting a plan': {
    preset: 'offer',
    path: '/your-plan',
    slow: '**/accept',
    press: (page) => page.getByRole('button', { name: 'Start this plan' }).click(),
    next: 'How is today?',
  },
  'swapping an activity': {
    preset: 'home',
    path: '/plan',
    slow: '**/swap',
    press: async (page) => {
      await page.getByRole('link', { name: /^Swap/ }).first().click()
      await page.getByRole('button', { name: /^Choose/ }).first().click()
    },
    next: 'Your week',
  },
}

for (const [what, { preset, path, slow, press, next }] of Object.entries(movingOn)) {
  test(`help opened after ${what} stays until the user closes it`, async ({ page }) => {
    await open(page, preset, path)
    await page.waitForLoadState('networkidle')
    const held: Route[] = []
    await page.route(slow, (route) => (held.push(route) > 1 ? route.continue() : undefined))
    await press(page)
    await expect.poll(() => held.length).toBe(1)
    await control(page, 'I need more help').click()
    await expect(page.getByRole('heading', { level: 1, name: 'Talk to someone' })).toBeFocused()
    await held[0]!.continue()
    await page.waitForLoadState('networkidle')
    await page.waitForTimeout(300)
    await expect(page.getByRole('dialog', { name: 'Help' })).toBeVisible()
    await page.getByRole('button', { name: 'Close' }).click()
    await expect(page.getByRole('dialog')).toHaveCount(0)
    await expect(page.getByRole('heading', { name: next })).toBeVisible()
  })
}
