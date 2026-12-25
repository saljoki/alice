import { expect, type Page, type Route, test } from '@playwright/test'
import { readFile } from 'node:fs/promises'
import { expectFitsNarrowPhone, expectGoodDialog, expectGoodScreen, fillInNext, open } from './support.ts'

const enterCode = async (page: Page, code = '123456') => fillInNext(page, 'Code', code)

/** The user was in another tab, for example to read the code in their mailbox. */
const comeBackToTab = async (page: Page) => {
  await page.evaluate(() => window.dispatchEvent(new Event('visibilitychange')))
  await page.waitForLoadState('networkidle')
}

/** Breaks one kind of write, and leaves every read alone. */
const breakWrites = (page: Page, path: string) =>
  page.route(`**/api${path}`, (route) => (route.request().method() === 'GET' ? route.fallback() : route.fulfill({ status: 500 })))

test.describe('plan and time', () => {
  test('changes the focus of the week', async ({ page }) => {
    await open(page, 'home', '/settings/plan')
    const sent = page.waitForRequest((request) => request.method() === 'PUT')
    await page.getByRole('radio', { name: 'Move Connect' }).check()
    await page.getByRole('button', { name: 'Save plan' }).click()
    expect((await sent).postDataJSON()).toEqual({ plan: 'flexible', focusAreas: ['move', 'connect'] })
    await expect(page.getByText('Saved. Your week follows this focus now.')).toBeVisible()
    await page.getByRole('link', { name: 'Settings' }).click()
    await expect(page.getByText('A flexible week: Move and Connect')).toBeVisible()
  })

  test('asks for a focus when someone without a plan wants one', async ({ page }) => {
    await open(page, 'core-only', '/settings/plan')
    await expect(page.getByRole('radio', { name: 'No plan for now' })).toBeChecked()
    await page.getByRole('radio', { name: 'A flexible week' }).check()
    await page.getByRole('button', { name: 'Save plan' }).click()
    await expect(page.getByText('Choose one to go on.')).toBeVisible()
    await expectGoodScreen(page)
    await page.getByRole('radio', { name: 'Calm' }).check()
    await page.getByRole('button', { name: 'Save plan' }).click()
    await expect(page.getByText('Saved. Your week')).toBeVisible()
    await page.getByRole('link', { name: 'Plan', exact: true }).click()
    await expect(page.getByText('0 of 3')).toBeVisible()
  })

  test('offers the Calm Programme only where it exists', async ({ page }) => {
    await open(page, 'home', '/settings/plan')
    await expect(page.getByRole('radio', { name: 'No plan for now' })).toBeVisible()
    await expect(page.getByRole('radio', { name: 'The Calm Programme' })).toHaveCount(0)
    await open(page, 'calm', '/settings/plan')
    await expect(page.getByRole('radio', { name: 'The Calm Programme' })).toBeChecked()
  })

  test('changes the time and says when it counts', async ({ page }) => {
    await open(page, 'home', '/settings/plan')
    await page.getByRole('group', { name: 'How many days a week suit you?' }).getByRole('radio', { name: '2', exact: true }).check()
    await page.getByRole('group', { name: 'How many minutes' }).getByRole('radio', { name: '45', exact: true }).check()
    const sent = page.waitForRequest('**/api/profile')
    await page.getByRole('button', { name: 'Save time' }).click()
    expect((await sent).postDataJSON()).toEqual({ daysPerWeek: 2, minutesPerDay: 45 })
    await expect(page.getByText('your next one is made for the new time')).toBeVisible()
    await page.reload()
    await expect(page.getByRole('group', { name: 'How many days' }).getByRole('radio', { name: '2' })).toBeChecked()
  })

  test('doesn’t promise a new week to someone without one', async ({ page }) => {
    for (const [preset, words] of [['calm', 'fit the new time from now on'], ['core-only', 'as soon as you choose a plan']] as const) {
      await open(page, preset, '/settings/plan')
      await page.getByRole('button', { name: 'Save time' }).click()
      await expect(page.getByText(words)).toBeVisible()
      await expect(page.getByText('This week stays as it is')).toHaveCount(0)
    }
  })

  test('says when saving didn’t work and keeps the choice', async ({ page }) => {
    await open(page, 'home', '/settings/plan')
    await breakWrites(page, '/allocation/current')
    await page.getByRole('radio', { name: 'No plan for now' }).check()
    await page.getByRole('button', { name: 'Save plan' }).click()
    await expect(page.getByRole('alert')).toContainText('Try again')
    await expect(page.getByRole('radio', { name: 'No plan for now' })).toBeChecked()
    await page.unroute('**/api/allocation/current')
    await page.getByRole('button', { name: 'Save plan' }).click()
    await expect(page.getByText('Saved. The daily check-in')).toBeVisible()
  })
})

test.describe('consent', () => {
  test('explains what withdrawing does, locks, and opens again after a new agreement', async ({ page }) => {
    await open(page, 'home', '/settings/privacy')
    await page.getByRole('button', { name: 'Withdraw Use of my health information' }).click()
    const dialog = page.getByRole('dialog', { name: 'Withdraw your consent?' })
    await expect(dialog).toContainText('stops using your data straight away')
    await expect(dialog).toContainText('For 30 days you can agree again')
    await expect(dialog).toContainText('deleted for good')
    await expectGoodDialog(page)
    await page.keyboard.press('Escape')
    await expect(page.getByRole('dialog')).toHaveCount(0)
    await expect(page.getByText('You agreed on')).toHaveCount(2)

    await page.getByRole('button', { name: 'Withdraw Use of my health information' }).click()
    await dialog.getByRole('button', { name: 'Withdraw my consent' }).click()
    await expect(page).toHaveURL('/locked')
    await expect(page.getByRole('heading', { level: 1, name: 'Alice is paused' })).toBeVisible()
    await page.goto('/plan')
    await expect(page).toHaveURL('/locked')

    const box = page.getByRole('checkbox', { name: 'Use of my health information' })
    await expect(box).not.toBeChecked()
    await page.getByRole('button', { name: 'Agree and carry on' }).click()
    await expect(page.getByText('Tick this if you agree.')).toBeVisible()
    await expect(box).toBeFocused()
    await page.keyboard.press('Space')
    await expect(box).toBeChecked()
    await page.getByRole('button', { name: 'Agree and carry on' }).click()
    await expect(page).toHaveURL('/')
    await expect(page.getByText('1 of 3')).toBeVisible()
  })

  test('offers the export before withdrawing', async ({ page }) => {
    await open(page, 'home', '/settings/privacy')
    await page.getByRole('button', { name: 'Withdraw Use of my data to run Alice' }).click()
    await page.getByRole('button', { name: 'Download my data first' }).click()
    await expect(page.getByRole('button', { name: 'Download my data' })).toBeFocused()
    await expect(page).toHaveURL('/settings/privacy')
  })

  test('changes the reminders without a question', async ({ page }) => {
    await open(page, 'home', '/settings/privacy')
    await page.getByRole('button', { name: 'I agree Reminders' }).click()
    await expect(page.getByRole('button', { name: 'Withdraw Reminders' })).toBeVisible()
    await page.getByRole('button', { name: 'Withdraw Reminders' }).click()
    await expect(page.getByRole('button', { name: 'I agree Reminders' })).toBeVisible()
    await expect(page).toHaveURL('/settings/privacy')
  })

  test('a withdrawal that didn’t arrive says so and changes nothing', async ({ page }) => {
    await open(page, 'home', '/settings/privacy')
    await breakWrites(page, '/consents')
    await page.getByRole('button', { name: 'Withdraw Use of my data to run Alice' }).click()
    await page.getByRole('button', { name: 'Withdraw my consent' }).click()
    await expect(page.getByRole('alert')).toContainText('Try again')
    await expect(page.getByRole('button', { name: 'Withdraw Use of my data to run Alice' })).toBeVisible()
  })

  test('help, SOS and sign-out work while locked', async ({ page }) => {
    await open(page, 'locked-service', '/locked')
    await page.getByRole('link', { name: 'I need more help' }).click()
    await expect(page.getByRole('link', { name: 'Call 116 123' })).toBeVisible()
    await page.getByRole('button', { name: 'Close' }).click()
    await page.getByRole('button', { name: 'Sign out' }).click()
    await expect(page).toHaveURL('/welcome')
  })
})

test.describe('a copy of the data', () => {
  test('is one file', async ({ page }) => {
    await open(page, 'home', '/settings/privacy')
    const waiting = page.waitForEvent('download')
    await page.getByRole('button', { name: 'Download my data' }).click()
    const file = await waiting
    expect(file.suggestedFilename()).toMatch(/^alice-data-\d{4}-\d{2}-\d{2}\.json$/)
    expect(JSON.parse(await readFile(await file.path(), 'utf8'))).toHaveProperty('email', 'someone@example.com')
    await expect(page.getByText('Your data is in your downloads.')).toBeVisible()
  })

  test('needs a fresh sign-in, and goes on by itself after it', async ({ page }) => {
    await open(page, 'stale-sign-in', '/settings/privacy')
    await page.getByRole('button', { name: 'Download my data' }).click()
    await expect(page.getByRole('heading', { name: 'First, let’s check it’s you' })).toBeFocused()
    await expect(page.getByText('someone@example.com')).toBeVisible()
    await page.getByRole('button', { name: 'Send me a code' }).click()
    await enterCode(page, '000000')
    await expect(page.getByText('That code doesn’t match')).toBeVisible()
    await expectGoodScreen(page)
    const waiting = page.waitForEvent('download')
    await enterCode(page)
    await waiting
    await expect(page).toHaveURL('/settings/privacy')
  })

  test('gives the focus back when the user would rather not', async ({ page }) => {
    await open(page, 'stale-sign-in', '/settings/privacy')
    await page.getByRole('button', { name: 'Download my data' }).click()
    await page.getByRole('button', { name: 'Not now' }).click()
    await expect(page.getByRole('button', { name: 'Download my data' })).toBeFocused()
  })

  test('is there while the account is locked', async ({ page }) => {
    await open(page, 'locked-health', '/locked')
    const waiting = page.waitForEvent('download')
    await page.getByRole('button', { name: 'Download my data' }).click()
    await waiting
  })
})

test('a locked account asks for a full sign-in before it hands out anything', async ({ page }) => {
  await open(page, 'locked-stale', '/locked')
  await page.getByRole('button', { name: 'Download my data' }).click()
  await expect(page.getByRole('heading', { name: 'First, let’s check it’s you' })).toBeFocused()
  await page.getByLabel('Email address').fill('other@example.com')
  await page.keyboard.press('Enter')
  await enterCode(page)
  await expect(page.getByText('There’s no account with that address.')).toBeVisible()
  await expectGoodScreen(page)
  await page.getByLabel('Email address').fill('someone@example.com')
  await page.keyboard.press('Enter')
  await enterCode(page)
  await expect(page.getByLabel('Code')).toHaveCount(0)
  await expect(page.getByRole('heading', { level: 1, name: 'Alice is paused' })).toBeFocused()
  const waiting = page.waitForEvent('download')
  await page.getByRole('button', { name: 'Download my data' }).click()
  await waiting
})

test('a trip to the mailbox leaves the form for the code alone', async ({ page }) => {
  await open(page, 'locked-stale', '/locked')
  await page.getByRole('button', { name: 'Download my data' }).click()
  await page.getByLabel('Email address').fill('someone@example.com')
  await page.keyboard.press('Enter')
  await enterCode(page, '123')
  await comeBackToTab(page)
  await expect(page.getByLabel('Code')).toHaveValue('123')
})

test('right after a withdrawal the address is still known', async ({ page }) => {
  await open(page, 'stale-sign-in', '/settings')
  await expect(page.getByText('someone@example.com')).toBeVisible()
  await page.getByRole('link', { name: 'Privacy and consent' }).click()
  await page.getByRole('button', { name: 'Withdraw Use of my health information' }).click()
  await page.getByRole('button', { name: 'Withdraw my consent' }).click()
  await page.getByRole('button', { name: 'Download my data' }).click()
  await page.getByRole('button', { name: 'Send me a code' }).click()
  await enterCode(page, '123')
  await page.clock.setFixedTime(Date.now() + 60_000)
  await comeBackToTab(page)
  await expect(page.getByLabel('Code')).toHaveValue('123')
  const waiting = page.waitForEvent('download')
  await enterCode(page)
  await waiting
})

test.describe('account', () => {
  test('changes the email address', async ({ page }) => {
    await open(page, 'home', '/settings/account')
    await page.getByRole('button', { name: 'Change my email address' }).click()
    await page.getByRole('button', { name: 'Send me a code' }).click()
    await expect(page.getByText('Enter an email address like')).toBeVisible()
    await page.getByLabel('Your new email address').fill('known@example.com')
    await page.keyboard.press('Enter')
    await enterCode(page)
    await expect(page.getByText('Another account already uses this address.')).toBeVisible()
    await page.getByRole('button', { name: 'Use another address' }).click()
    await page.getByLabel('Your new email address').fill('moved@example.com')
    await page.getByRole('button', { name: 'Send me a code' }).click()
    await expect(page.getByText('We sent a 6-digit code to moved@example.com')).toBeVisible()
    await expectGoodScreen(page)
    await enterCode(page)
    await expect(page.getByText('That’s your new address.')).toBeVisible()
    await expect(page.getByText('moved@example.com')).toBeVisible()
  })

  test('says that the second code is on its way, and forgets a failure that is over', async ({ page }) => {
    await open(page, 'stale-sign-in', '/settings/account')
    await page.getByRole('button', { name: 'Change my email address' }).click()
    await page.getByLabel('Your new email address').fill('moved@example.com')
    await page.getByRole('button', { name: 'Send me a code' }).click()
    await expect(page.getByRole('heading', { name: 'First, let’s check it’s you' })).toBeVisible()
    await page.getByRole('button', { name: 'Send me a code' }).click()
    const held: Route[] = []
    await page.route('**/api/identity/email-change', (route) => void held.push(route))
    await enterCode(page)
    await expect(page.getByRole('status')).toHaveText('Sending a code to moved@example.com')
    await expect(page.getByLabel('Code')).toHaveCount(0)
    await expect(page.getByRole('heading', { name: 'Email address' })).toBeFocused()
    await held[0]!.abort()
    await expect(page.getByRole('alert')).toContainText('You seem to be offline')
    await page.getByRole('button', { name: 'Keep the address I have' }).click()
    await page.getByRole('button', { name: 'Change my email address' }).click()
    await expect(page.getByLabel('Your new email address')).toBeVisible()
    await expect(page.getByRole('alert')).toHaveCount(0)
  })

  test('deletes the account after a question and a fresh sign-in, and shows the date', async ({ page }) => {
    await open(page, 'stale-sign-in', '/settings/account')
    await page.getByRole('button', { name: 'Delete my account' }).click()
    await expect(page.getByRole('dialog')).toContainText('This can’t be undone')
    await expect(page.getByRole('button', { name: 'Keep my account' })).toBeFocused()
    await expectGoodDialog(page)
    await page.keyboard.press('Enter')
    await expect(page.getByRole('dialog')).toHaveCount(0)

    await page.getByRole('button', { name: 'Delete my account' }).click()
    await page.getByRole('dialog').getByRole('button', { name: 'Delete my account' }).click()
    await page.getByRole('button', { name: 'Not now' }).click()
    await expect(page.getByRole('button', { name: 'Delete my account' })).toBeFocused()

    await page.keyboard.press('Enter')
    await page.getByRole('dialog').getByRole('button', { name: 'Delete my account' }).click()
    await page.getByRole('button', { name: 'Send me a code' }).click()
    // Whoever thinks again at the last moment must know what the code does, and find a way out.
    await expect(page.getByText('Your account closes as soon as you enter the code.')).toBeVisible()
    await page.getByRole('button', { name: 'Not now' }).click()
    await expect(page.getByRole('button', { name: 'Delete my account' })).toBeFocused()

    await page.keyboard.press('Enter')
    await page.getByRole('dialog').getByRole('button', { name: 'Delete my account' }).click()
    await page.getByRole('button', { name: 'Send me a code' }).click()
    await enterCode(page)
    await expect(page).toHaveURL('/locked')
    await expect(page.getByRole('heading', { level: 1, name: 'Your account will be deleted' })).toBeVisible()
    await expect(page.getByText(/gone by \d{1,2} \w+ \d{4}\./)).toBeVisible()
    await expect(page.getByRole('button', { name: 'Agree and carry on' })).toHaveCount(0)
    await page.goto('/')
    await expect(page).toHaveURL('/locked')
  })

  test('signs out', async ({ page }) => {
    await open(page, 'home', '/settings')
    await page.getByRole('button', { name: 'Sign out' }).click()
    await expect(page).toHaveURL('/welcome')
    await page.goto('/settings')
    await expect(page).toHaveURL('/welcome')
  })

  test('says so when only this device was signed out', async ({ page }) => {
    await open(page, 'home', '/settings/account')
    await page.route('**/api/auth/sign-out-everywhere', (route) => route.fulfill({ status: 401 }))
    await page.getByRole('button', { name: 'Sign out on all devices' }).click()
    await expect(page).toHaveURL('/sign-in')
    await expect(page.getByRole('alert')).toContainText('your other devices may still be signed in')
    await expectGoodScreen(page)
    await expectFitsNarrowPhone(page)
  })

  test('signs out on all devices', async ({ page }) => {
    await open(page, 'home', '/settings/account')
    await page.getByRole('button', { name: 'Sign out on all devices' }).click()
    await expect(page).toHaveURL('/welcome')
    await page.goto('/settings')
    await expect(page).toHaveURL('/welcome')
  })

  test.describe('on a device in another time zone', () => {
    test.use({ timezoneId: 'Europe/Paris' })
    test('can take the days along', async ({ page }) => {
      await open(page, 'home', '/settings/account')
      await expect(page.getByText('midnight in London')).toBeVisible()
      await page.getByRole('button', { name: 'Use Paris, as on this device' }).click()
      await expect(page.getByText('midnight in Paris')).toBeVisible()
      await expect(page.getByRole('status')).toContainText('Your days follow Paris time now.')
      await expect(page.getByRole('heading', { name: 'Your time zone' })).toBeFocused()
    })
  })
})

test('settings are reachable by keyboard, and the colours are remembered', async ({ page }) => {
  await open(page, 'home', '/settings')
  await page.getByRole('link', { name: 'Your account', exact: true }).focus()
  await page.keyboard.press('Tab')
  await expect(page.getByRole('link', { name: 'Privacy and consent' })).toBeFocused()
  await page.keyboard.press('Enter')
  await expect(page.getByRole('heading', { level: 1, name: 'Privacy and consent' })).toBeFocused()
  await page.goBack()
  await page.getByRole('radio', { name: 'Dark' }).check()
  await page.reload()
  await expect(page.locator('html')).toHaveAttribute('data-theme', 'dark')
  await expect(page.getByRole('radio', { name: 'Dark' })).toBeChecked()
})

test('someone who hasn’t finished joining can already leave or withdraw', async ({ page }) => {
  await open(page, 'questionnaires')
  await page.getByRole('link', { name: 'Privacy and consent' }).click()
  await expect(page).toHaveURL('/settings/privacy')
  await expect(page.getByRole('button', { name: 'Withdraw Use of my data to run Alice' })).toBeVisible()
  await expectFitsNarrowPhone(page)
})
