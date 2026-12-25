import { expect, type Page, type Route, test } from '@playwright/test'
import { expectFitsNarrowPhone, expectGoodScreen, fillInNext, open } from './support.ts'

const thisYear = new Date().getFullYear()

const agree = async (page: Page) => {
  await page.getByText('Use of my data to run Alice').click()
  await page.getByText('Use of my health information').click()
  await page.getByRole('button', { name: 'Continue' }).click()
}
const enterYear = async (page: Page, year: number) => {
  await fillInNext(page, 'Year of birth', String(year))
  await page.getByRole('button', { name: 'Continue' }).click()
}
const askForCode = async (page: Page, email: string) => {
  // The first screen that opens leaves the focus alone.
  if (page.url().includes('/sign-in')) await page.getByLabel('Email address').fill(email)
  else await fillInNext(page, 'Email address', email)
  await page.getByRole('button', { name: 'Send me a code' }).click()
}
const nothingKept = 'We haven’t kept anything you entered.'
const chooseTime = async (page: Page) => {
  await page.getByRole('group', { name: 'How many days a week' }).getByRole('radio', { name: '3', exact: true }).check()
  await page.getByRole('group', { name: 'How many minutes' }).getByRole('radio', { name: '30', exact: true }).check()
}

/** Everything that would tell the backend something. Reads of the session and of the help texts tell it nothing. */
const watchWrites = (page: Page) => {
  const writes: { url: string; body: unknown }[] = []
  page.on('request', (request) => {
    if (request.method() !== 'GET') writes.push({ url: new URL(request.url()).pathname, body: request.postDataJSON() })
  })
  return writes
}

test('joining goes from consent to the first questions, and every step is accessible', async ({ page }) => {
  const writes = watchWrites(page)
  await open(page, 'signed-out')
  await page.getByRole('link', { name: 'Get started' }).click()
  for (const box of await page.getByRole('checkbox').all()) await expect(box).not.toBeChecked()
  await expectGoodScreen(page)
  await agree(page)

  await expect(page.getByRole('heading', { name: 'What year were you born?' })).toBeFocused()
  await expectGoodScreen(page)
  expect(writes).toEqual([])
  await enterYear(page, 1990)

  await expect(page.getByRole('heading', { name: 'What’s your email address?' })).toBeFocused()
  await expectGoodScreen(page)
  expect(writes).toEqual([])
  await askForCode(page, 'new@example.com')

  await expect(page.getByRole('heading', { name: 'Check your email' })).toBeFocused()
  await expect(page.getByText('new@example.com')).toBeVisible()
  await expectGoodScreen(page)
  await expectFitsNarrowPhone(page)
  await fillInNext(page, 'Code', '123 456')

  await expect(page).toHaveURL('/about-you')
  expect(writes.find((one) => one.url === '/api/account')?.body).toMatchObject({
    birthYear: 1990,
    turned18: false,
    timeZone: 'Europe/London',
    consents: [
      { type: 'service', given: true },
      { type: 'health_data', given: true },
    ],
  })
  expect(await page.evaluate(() => sessionStorage.getItem('alice.join'))).toBeNull()
  await expect(page.getByText('cm and kg')).toHaveCount(0)
  await chooseTime(page)
  await page.getByRole('button', { name: 'Continue' }).click()
  await expect(page).toHaveURL('/questionnaires')
  await expect(page.getByRole('link', { name: 'Start' })).toBeVisible()
  // Sex was skipped, so it isn't sent.
  expect(writes.find((one) => one.url === '/api/profile')?.body).toEqual({ daysPerWeek: 3, minutesPerDay: 30 })
})

test('the required consents are needed, and the first one gets the focus', async ({ page }) => {
  await open(page, 'signed-out', '/join')
  await page.getByRole('button', { name: 'Continue' }).click()
  await expect(page.getByText('Alice can’t work without this')).toHaveCount(2)
  await expect(page.getByRole('checkbox', { name: 'Use of my data' })).toBeFocused()
  await expectGoodScreen(page)
  await expectFitsNarrowPhone(page)
  await page.keyboard.press('Space')
  await expect(page.getByText('Alice can’t work without this')).toHaveCount(1)
})

test('joining works with the keyboard alone', async ({ page }) => {
  await open(page, 'signed-out', '/join')
  const press = (...keys: string[]) => keys.reduce(async (before, key) => before.then(() => page.keyboard.press(key)), Promise.resolve())
  await page.getByRole('checkbox').first().focus()
  await press('Space', 'Tab', 'Space', 'Tab', 'Enter')
  await expect(page.getByRole('heading', { name: 'What year were you born?' })).toBeFocused()
  await press('Tab')
  await page.keyboard.type('1990')
  await press('Enter')
  await expect(page.getByRole('heading', { name: 'What’s your email address?' })).toBeFocused()
  await press('Tab')
  await page.keyboard.type('new@example.com')
  await press('Enter')
  await expect(page.getByRole('heading', { name: 'Check your email' })).toBeFocused()
  await press('Tab')
  await page.keyboard.type('123456')
  await expect(page).toHaveURL('/about-you')
})

test('someone under 18 is refused kindly, gets help, and nothing is sent or kept (D-30)', async ({ page }) => {
  const writes = watchWrites(page)
  await open(page, 'signed-out', '/join')
  await agree(page)
  await enterYear(page, thisYear - 17)
  await expect(page.getByRole('heading', { name: 'Alice is for people aged 18 and over' })).toBeFocused()
  await expect(page.getByRole('link', { name: 'Call 116 123' })).toBeVisible()
  await expect(page.getByText(nothingKept)).toBeVisible()
  await expectGoodScreen(page)
  await expectFitsNarrowPhone(page)
  expect(writes).toEqual([])
  expect(await page.evaluate(() => sessionStorage.length)).toBe(0)
})

const goneSoon = 'Your email address and anything else that reached us will be gone within 3 days at the latest.'

const signInThenJoin = async (page: Page, year: number) => {
  await open(page, 'signed-out', '/sign-in')
  await askForCode(page, 'new@example.com')
  await fillInNext(page, 'Code', '123456')
  await page.getByRole('link', { name: 'Create an account' }).click()
  await agree(page)
  await enterYear(page, year)
}

test('an address that was confirmed before is deleted at once if its owner is under 18, without saying why', async ({ page }) => {
  const writes = watchWrites(page)
  const held: Route[] = []
  await page.route('**/api/auth/abandon-signup', (route) => void held.push(route))
  await signInThenJoin(page, thisYear - 17)
  await expect(page.getByRole('heading', { name: 'Alice is for people aged 18 and over' })).toBeFocused()
  await expect(page.getByText(goneSoon)).toBeVisible()
  await expectFitsNarrowPhone(page)
  await expect.poll(() => held).toHaveLength(1)
  await held[0]!.continue()
  await expect(page.getByText(nothingKept)).toBeVisible()
  await expect(page.getByRole('heading', { name: 'Alice is for people aged 18 and over' })).toBeFocused()
  expect(writes.slice(2)).toEqual([{ url: '/api/auth/abandon-signup', body: { signupToken: 'mock-signup-token' } }])
  expect(await page.evaluate(() => sessionStorage.length)).toBe(0)
})

test('an address that can’t be deleted at once is not said to be gone, also after a reload', async ({ page }) => {
  await page.route('**/api/auth/abandon-signup', (route) => route.abort())
  await signInThenJoin(page, thisYear - 17)
  await expect(page.getByRole('link', { name: 'Call 116 123' })).toBeVisible()
  await expect(page.getByText(goneSoon)).toBeVisible()
  await page.reload()
  await expect(page.getByText(goneSoon)).toBeVisible()
})

test('someone who goes back to another year after asking for a code hears that the address is still there', async ({ page }) => {
  const writes = watchWrites(page)
  await open(page, 'signed-out', '/join')
  await agree(page)
  await enterYear(page, 1990)
  await askForCode(page, 'new@example.com')
  await expect(page.getByLabel('Code')).toBeVisible()
  await page.goBack()
  await expect(page.getByLabel('Email address')).toBeVisible()
  await page.goBack()
  await enterYear(page, thisYear - 17)
  await expect(page.getByText(goneSoon)).toBeVisible()
  expect(writes.map((one) => one.url)).toEqual(['/api/auth/code'])
})

test('a mistyped address is not said to be gone when only the right one can be deleted', async ({ page }) => {
  await open(page, 'signed-out', '/sign-in')
  await askForCode(page, 'mew@example.com')
  await page.getByRole('button', { name: 'Use another address' }).click()
  await askForCode(page, 'new@example.com')
  await fillInNext(page, 'Code', '123456')
  await page.getByRole('link', { name: 'Create an account' }).click()
  await agree(page)
  const deleted = page.waitForResponse('**/api/auth/abandon-signup')
  await enterYear(page, thisYear - 17)
  await deleted
  await expect(page.getByText(goneSoon)).toBeVisible()
  await expect(page.getByText(nothingKept)).toHaveCount(0)
})

test('an address is not said to be gone if asking for the code failed: the server may have it', async ({ page }) => {
  await page.route('**/api/auth/code', (route) => route.fulfill({ status: 503, json: { code: 'email_not_sent' } }))
  await open(page, 'signed-out', '/sign-in')
  await askForCode(page, 'new@example.com')
  await expect(page.getByText('We couldn’t send the email just now.')).toBeVisible()
  await page.getByRole('link', { name: 'Get started' }).click()
  await agree(page)
  await enterYear(page, thisYear - 17)
  await expect(page.getByText(goneSoon)).toBeVisible()
})

/** The first answer about the account gets lost, and then someone corrects their year. */
const correctTheYearAfterAFailure = async (page: Page) => {
  await page.route('**/api/account', (route) => route.abort())
  await open(page, 'signed-out', '/join')
  await agree(page)
  await enterYear(page, 1990)
  await askForCode(page, 'new@example.com')
  await fillInNext(page, 'Code', '123456')
  await expect(page.getByRole('button', { name: 'Try again' })).toBeVisible()
  await page.goBack()
  await expect(page.getByRole('heading', { name: 'What’s your email address?' })).toBeVisible()
  await page.goBack()
  await enterYear(page, thisYear - 17)
  await expect(page.getByRole('heading', { name: 'Alice is for people aged 18 and over' })).toBeVisible()
}

test('someone under 18 whose account was already created hears that, and how to delete it', async ({ page }) => {
  await page.route('**/api/auth/abandon-signup', (route) => route.fulfill({ status: 409, json: { code: 'account_exists' } }))
  await correctTheYearAfterAFailure(page)
  await expect(page.getByText('An account was already set up with your email address.')).toBeVisible()
  await expect(page.getByText(nothingKept)).toHaveCount(0)
  await expectGoodScreen(page)
  await page.getByRole('link', { name: 'have it deleted' }).click()
  await expect(page.getByRole('heading', { name: 'Deleting your account' })).toBeVisible()
})

test('after a failed try to create the account, the year of birth is not said to be gone', async ({ page }) => {
  const deleted = page.waitForResponse('**/api/auth/abandon-signup')
  await correctTheYearAfterAFailure(page)
  await deleted
  await expect(page.getByText(goneSoon)).toBeVisible()
})

test('the help for someone under 18 stays when a late answer says that the sign-up is gone', async ({ page }) => {
  const held: Route[] = []
  await page.route('**/api/account', (route) => void held.push(route))
  await signInThenJoin(page, 1990)
  await expect.poll(() => held).toHaveLength(1)
  await page.goBack()
  await enterYear(page, thisYear - 17)
  await expect(page.getByRole('heading', { name: 'Alice is for people aged 18 and over' })).toBeFocused()
  const answered = page.waitForResponse('**/api/account')
  await held[0]!.fulfill({ status: 422, json: { code: 'invalid_signup_token' } })
  await answered
  await expect(page.getByText(goneSoon)).toBeVisible()
  await expect(page.getByRole('link', { name: 'Call 116 123' })).toBeVisible()
})

test('someone turning 18 this year is asked whether they already have', async ({ page }) => {
  const writes = watchWrites(page)
  await open(page, 'signed-out', '/join')
  await agree(page)
  await enterYear(page, thisYear - 18)
  await expect(page.getByRole('heading', { name: 'Have you already turned 18?' })).toBeFocused()
  await expectGoodScreen(page)
  await page.getByRole('button', { name: 'Continue' }).click()
  await expect(page.getByText('Choose one of the two.')).toBeVisible()
  await page.getByText('Not yet').click()
  await page.getByRole('button', { name: 'Continue' }).click()
  await expect(page.getByRole('heading', { name: 'Alice is for people aged 18 and over' })).toBeVisible()
  expect(writes).toEqual([])

  await open(page, 'signed-out', '/join')
  await agree(page)
  await enterYear(page, thisYear - 18)
  await page.getByText('Yes', { exact: true }).click()
  await page.getByRole('button', { name: 'Continue' }).click()
  await askForCode(page, 'new@example.com')
  await fillInNext(page, 'Code', '123456')
  await expect(page).toHaveURL('/about-you')
  expect(writes.find((one) => one.url === '/api/account')?.body).toMatchObject({ turned18: true })
})

test('a year that can’t be right is asked again', async ({ page }) => {
  await open(page, 'signed-out', '/join')
  await agree(page)
  for (const year of [90, 1850, thisYear + 1]) {
    await enterYear(page, year)
    await expect(page.getByText('Enter the year with four digits')).toBeVisible()
    await expect(page.getByLabel('Year of birth')).toBeFocused()
  }
})

test('nobody can skip the age check with an address, and a reload keeps the step', async ({ page }) => {
  await open(page, 'signed-out', '/welcome')
  await page.goto('/join?step=email')
  await expect(page.getByRole('heading', { name: 'Your data, your choice' })).toBeVisible()
  await agree(page)
  await enterYear(page, 1990)
  await askForCode(page, 'new@example.com')
  await expect(page.getByLabel('Code')).toBeVisible()
  await page.reload()
  await expect(page.getByText('new@example.com')).toBeVisible()
  await page.goBack()
  await expect(page.getByLabel('Email address')).toHaveValue('new@example.com')
})

test('a wrong code can be corrected, and a new one ordered', async ({ page }) => {
  await open(page, 'signed-out', '/sign-in')
  await expectGoodScreen(page)
  await askForCode(page, 'not an address')
  await expect(page.getByText('Enter an email address like')).toBeVisible()
  await askForCode(page, 'known@example.com')
  await fillInNext(page, 'Code', '999999')
  await expect(page.getByText('That code doesn’t match')).toBeVisible()
  await expect(page.getByLabel('Code')).toBeFocused()
  await expectGoodScreen(page)
  await page.getByRole('button', { name: 'Send a new code' }).click()
  await expect(page.getByText('A new code is on its way')).toBeVisible()
  await expect(page.getByLabel('Code')).toHaveValue('')
  await fillInNext(page, 'Code', '123456')
  await expect(page).toHaveURL('/')
  await expect(page.getByRole('navigation', { name: 'Main' })).toBeVisible()
})

test('someone who signs in without an account can create one without a second code', async ({ page }) => {
  const writes = watchWrites(page)
  await open(page, 'signed-out', '/sign-in')
  await askForCode(page, 'new@example.com')
  await fillInNext(page, 'Code', '123456')
  await expect(page.getByRole('heading', { name: 'You’re new here' })).toBeFocused()
  await expectGoodScreen(page)
  await page.getByRole('link', { name: 'Create an account' }).click()
  await agree(page)
  await enterYear(page, 1990)
  await expect(page).toHaveURL('/about-you')
  expect(writes.filter((one) => one.url === '/api/auth/code')).toHaveLength(1)
})

test('when creating the account fails, one press tries again', async ({ page }) => {
  await open(page, 'signed-out', '/join')
  await agree(page)
  await enterYear(page, 1990)
  await askForCode(page, 'new@example.com')
  await page.route('**/api/account', (route) => route.abort(), { times: 1 })
  await fillInNext(page, 'Code', '123456')
  await expect(page.getByRole('alert')).toContainText('You seem to be offline')
  await expectGoodScreen(page)
  await page.getByRole('button', { name: 'Try again' }).click()
  await expect(page).toHaveURL('/about-you')
})

test('a sign-up that took too long asks for a new code', async ({ page }) => {
  await open(page, 'signed-out', '/join')
  await agree(page)
  await enterYear(page, 1990)
  await askForCode(page, 'new@example.com')
  await page.route('**/api/account', (route) => route.fulfill({ status: 422, json: { code: 'invalid_signup_token' } }), { times: 1 })
  await fillInNext(page, 'Code', '123456')
  await expect(page.getByText('needs to be confirmed again')).toBeVisible()
  await page.getByRole('button', { name: 'Send me a code' }).click()
  await fillInNext(page, 'Code', '123456')
  await expect(page).toHaveURL('/about-you')
})

for (const [status, text] of [
  [429, 'Wait a few minutes'],
  [503, 'We couldn’t send the email'],
] as const) {
  test(`a code that can’t be sent (${status}) is explained`, async ({ page }) => {
    await open(page, 'signed-out', '/sign-in')
    await page.route('**/api/auth/code', (route) => route.fulfill({ status, json: { code: status === 429 ? 'too_many_requests' : 'email_not_sent' } }))
    await askForCode(page, 'known@example.com')
    await expect(page.getByRole('alert')).toContainText(text)
    await expect(page.getByLabel('Email address')).toHaveValue('known@example.com')
  })
}

test('about you asks for what is missing, and saves again after a failure', async ({ page }) => {
  await open(page, 'new', '/about-you')
  await page.getByRole('button', { name: 'Continue' }).click()
  await expect(page.getByText('Choose one to go on.')).toHaveCount(2)
  await expect(page.getByRole('radio').first()).toBeFocused()
  await expectGoodScreen(page)
  await expectFitsNarrowPhone(page)
  await chooseTime(page)
  await page.route('**/api/profile', (route) => route.abort(), { times: 1 })
  await page.getByRole('button', { name: 'Continue' }).click()
  await expect(page.getByRole('alert')).toContainText('offline')
  await page.getByRole('button', { name: 'Continue' }).click()
  await expect(page).toHaveURL('/questionnaires')
})

test('height, weight and willingness are asked only when the backend says so', async ({ page }) => {
  const writes = watchWrites(page)
  await open(page, 'new-calm', '/about-you')
  await expectGoodScreen(page)
  await chooseTime(page)
  await page.getByText('Yes, that would suit me').click()
  await page.getByText('Female').click()
  await page.getByRole('radio', { name: 'Feet and stone' }).check()
  await page.getByLabel('Feet', { exact: true }).fill('5')
  await page.getByLabel('Inches').fill('8')
  await page.getByRole('button', { name: 'Continue' }).click()
  await expect(page.getByText('Check this number.')).toBeVisible()
  await expect(page.getByLabel('Stone', { exact: true })).toBeFocused()
  await expectFitsNarrowPhone(page)
  await page.getByLabel('Stone', { exact: true }).fill('10')
  await page.getByRole('button', { name: 'Continue' }).click()
  await expect(page).toHaveURL('/questionnaires')
  expect(writes.at(-1)?.body).toEqual({
    sex: 'female', daysPerWeek: 3, minutesPerDay: 30, willingToFollowPlan: true, heightCm: 172.7, weightKg: 63.5,
  })
})

test('another address after a failed try gets its own code, and the account', async ({ page }) => {
  await open(page, 'signed-out', '/join')
  await agree(page)
  await enterYear(page, 1990)
  await askForCode(page, 'first@example.com')
  await page.route('**/api/account', (route) => route.fulfill({ status: 500 }), { times: 1 })
  await fillInNext(page, 'Code', '123456')
  await expect(page.getByRole('button', { name: 'Try again' })).toBeVisible()
  await page.goBack()
  await askForCode(page, 'second@example.com')
  await expect(page.getByRole('heading', { name: 'Check your email' })).toBeVisible()
  await expect(page.getByText('second@example.com')).toBeVisible()
})

test('looking up the code in another app doesn’t start the sign-in again', async ({ page }) => {
  await open(page, 'signed-out', '/sign-in')
  await askForCode(page, 'known@example.com')
  await expect(page.getByLabel('Code')).toBeVisible()
  await page.reload()
  await expect(page.getByText('known@example.com')).toBeVisible()
  await page.goBack()
  await expect(page.getByLabel('Email address')).toHaveValue('known@example.com')
  await page.goForward()
  await fillInNext(page, 'Code', '123456')
  await expect(page).toHaveURL('/')
  expect(await page.evaluate(() => JSON.stringify(sessionStorage))).not.toContain('known@example.com')
})

test('a mistake is announced when the focus is already in the field', async ({ page }) => {
  await open(page, 'signed-out', '/sign-in')
  await askForCode(page, 'known@example.com')
  await fillInNext(page, 'Code', '999999')
  await expect(page.getByRole('alert')).toContainText('That code doesn’t match')
})
