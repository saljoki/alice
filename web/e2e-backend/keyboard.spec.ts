import { expect, type Locator, type Page, test } from '@playwright/test'
import { answerAll } from './api.ts'
import { codeFor, newEmail, watchForErrors } from './support.ts'

/**
 * Tabs forwards until the control has the focus, as someone without a mouse has to. Playwright's Firefox stays on the last
 * control of a page, so there it goes back. In any other browser, staying would mean that the keyboard is trapped.
 */
async function tabTo(page: Page, target: Locator): Promise<void> {
  await expect(target).toBeVisible()
  const staysAtTheEnd = page.context().browser()?.browserType().name() === 'firefox'
  let key = 'Tab'
  for (let press = 0; press < 40; press++) {
    if (await target.evaluate((element) => element === document.activeElement)) return
    const before = await page.evaluateHandle(() => document.activeElement)
    await page.keyboard.press(key)
    if (staysAtTheEnd && (await before.evaluate((element) => element === document.activeElement))) key = 'Shift+Tab'
  }
  throw new Error(`Never reached ${target}`)
}
const press = async (page: Page, target: Locator, key = 'Enter') => {
  await tabTo(page, target)
  await page.keyboard.press(key)
}
const button = (page: Page, name: string) => page.getByRole('button', { name, exact: true })
/** After every change of screen the focus is on the new heading or a field below it, never lost. */
const arrived = async (page: Page, heading: string | RegExp) => {
  await expect(page.getByRole('heading', { level: 1, name: heading })).toBeVisible()
  await expect(page.locator('main :focus, dialog :focus')).toHaveCount(1)
}

test('the whole way from the first screen to a finished activity works with the keyboard alone', async ({ page }) => {
  const errors = watchForErrors(page)
  // Another journey may have moved the backend's clock.
  await page.clock.setSystemTime(new Date((await (await page.request.get('/local/time')).json()) as string))
  const email = newEmail()
  await page.goto('/')
  await press(page, page.getByRole('link', { name: 'Get started' }))
  await arrived(page, 'Your data, your choice')
  await press(page, page.getByRole('checkbox', { name: /Use of my data/ }), 'Space')
  await press(page, page.getByRole('checkbox', { name: /Use of my health/ }), 'Space')
  await press(page, button(page, 'Continue'))
  await tabTo(page, page.getByLabel('Year of birth'))
  await page.keyboard.type('1990')
  await page.keyboard.press('Enter')
  await tabTo(page, page.getByLabel('Email address'))
  await page.keyboard.type(email)
  await page.keyboard.press('Enter')
  await tabTo(page, page.getByLabel('Code'))
  await page.keyboard.type(await codeFor(page, email))
  await arrived(page, 'Time for yourself')
  await press(page, page.getByRole('group', { name: 'How many days' }).getByRole('radio').first(), 'ArrowRight')
  await press(page, page.getByRole('group', { name: 'How many minutes' }).getByRole('radio').first(), 'ArrowRight')
  await press(page, button(page, 'Continue'))
  await arrived(page, 'First, some questions')
  await press(page, page.getByRole('link', { name: 'Start' }))
  await expect(page.getByText('Question 1 of')).toBeVisible()
  await expect(page.locator('main :focus')).toHaveCount(1)

  await answerAll(page)
  await page.goto('/')
  await expect(page).toHaveURL('/your-plan')
  await press(page, button(page, 'Change the focus'))
  await expect(page.getByRole('radio', { checked: true })).toBeFocused()
  await press(page, button(page, 'Use this focus'))
  await expect(page.getByRole('heading', { name: 'A plan to start with' })).toBeFocused()
  await press(page, button(page, 'Start this plan'))
  await arrived(page, /\d/)

  await press(page, page.getByRole('slider', { name: 'Stress' }), 'ArrowRight')
  await press(page, page.getByRole('slider', { name: 'Mood' }), 'ArrowRight')
  await expect(page.getByText('You can change this until midnight.')).toBeVisible()
  await press(page, page.getByRole('link', { name: 'I need more help' }).filter({ visible: true }))
  await arrived(page, 'Talk to someone')
  await page.keyboard.press('Escape')
  await expect(page.getByRole('link', { name: 'I need more help' }).filter({ visible: true })).toBeFocused()

  await press(page, page.getByRole('link', { name: 'Plan', exact: true }).filter({ visible: true }))
  await arrived(page, 'Your week')
  await press(page, page.getByRole('button', { name: /^Skip/ }).last())
  await expect(page.locator('dialog :focus')).toHaveCount(1)
  await page.keyboard.press('Escape')
  await expect(page.getByRole('button', { name: /^Skip/ }).last()).toBeFocused()
  await press(page, page.getByRole('link', { name: /^Open/ }).first())
  await expect(page.locator('main :focus')).toHaveCount(1)
  await press(page, page.getByRole('button', { name: /^(Start|Begin)/ }))
  await press(page, button(page, 'Pause or stop'))
  await press(page, button(page, 'Carry on'))
  await expect(button(page, 'Pause or stop')).toBeFocused()
  await press(page, button(page, 'Pause or stop'))
  await press(page, button(page, 'End here'))
  await arrived(page, 'That’s fine for today')
  expect(errors).toEqual([])
})
