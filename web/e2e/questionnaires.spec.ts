import { expect, type Page, type Route, test } from '@playwright/test'
import type { AllocationState } from '../src/api/types.ts'
import { expectFitsNarrowPhone, expectGoodScreen, open } from './support.ts'

const question = (page: Page, text: string | RegExp) => page.getByRole('heading', { level: 2, name: text })
const answer = (page: Page, name: string) => page.getByRole('button', { name, exact: true }).click()

const yes = async (page: Page) => {
  await page.getByText('Yes', { exact: true }).click()
  await page.getByRole('button', { name: 'Continue' }).click()
}
const helpTitle = { name: 'Talk to someone' }

// A route that is still answering when a test ends would fail that test.
test.afterEach(({ page }) => page.unrouteAll({ behavior: 'ignoreErrors' }))

test('one tap answers, saves and goes on, and the parts follow in their order', async ({ page }) => {
  const saved: unknown[] = []
  page.on('request', (request) => {
    if (request.method() === 'PUT') saved.push(request.postDataJSON())
  })
  await open(page, 'questionnaires', '/questionnaires')
  await expect(page.getByText('2 of 120 questions answered')).toBeVisible()
  await expectGoodScreen(page)
  await expectFitsNarrowPhone(page)
  await page.getByRole('link', { name: 'Carry on' }).click()

  await expect(question(page, 'Example statement 1 about contact with others')).toBeFocused()
  await expect(page.getByText('Question 3 of 120')).toBeVisible()
  await expect(page.getByText('This wording is a draft')).toBeVisible()
  await expect(page).toHaveTitle('Your questions | Alice')
  await expectGoodScreen(page)
  await expectFitsNarrowPhone(page)
  await answer(page, 'Somewhat')
  await expect(question(page, 'Example statement 2 about contact with others')).toBeFocused()
  expect(saved).toEqual([{ answers: { loneliness_1: 2 } }])

  await page.getByRole('button', { name: 'Back' }).click()
  await expect(page.getByRole('button', { name: 'Somewhat', exact: true })).toHaveAttribute('aria-pressed', 'true')
  await page.getByRole('button', { name: 'Next' }).click()
  await answer(page, 'A little')
  await expect(question(page, 'Example statement 3 about contact with others')).toBeFocused()
  await answer(page, 'Not at all')

  await expect(page).toHaveURL('/questionnaires/pss10')
  await expect(question(page, 'The past month')).toBeFocused()
  await expect(page.getByText('10 questions, one at a time')).toBeVisible()
  await expectGoodScreen(page)
  await page.getByRole('button', { name: 'Start' }).click()
  await expect(page.getByText('Question 6 of 120')).toBeVisible()
})

test('answers can be given with number and arrow keys', async ({ page }) => {
  await open(page, 'questionnaires', '/questionnaires/loneliness')
  await expect(question(page, /statement 1/)).toBeFocused()
  await page.keyboard.press('9')
  await page.keyboard.press('2')
  await expect(question(page, /statement 2/)).toBeFocused()
  await page.keyboard.press('ArrowDown')
  await page.keyboard.press('ArrowDown')
  await expect(page.getByRole('button', { name: 'A little', exact: true })).toBeFocused()
  await page.keyboard.press('Enter')
  await expect(question(page, /statement 3/)).toBeFocused()
  await page.getByRole('button', { name: 'Back' }).click()
  await expect(page.getByRole('button', { name: 'A little', exact: true })).toHaveAttribute('aria-pressed', 'true')
})

test('a double tap answers one question, not two', async ({ page }) => {
  await open(page, 'questionnaires', '/questionnaires/loneliness')
  await page.getByRole('button', { name: 'Mostly', exact: true }).dblclick({ delay: 90 })
  await expect(question(page, /statement 2/)).toBeVisible()
  await page.waitForTimeout(400)
  await expect(question(page, /statement 2/)).toBeVisible()
})

test('a questionnaire resumes at the first open question', async ({ page }) => {
  await open(page, 'questionnaires', '/questionnaires/loneliness')
  await answer(page, 'Mostly')
  await expect(question(page, /statement 2/)).toBeVisible()
  await page.waitForLoadState('networkidle')
  await page.goto('/')
  await expect(page.getByText('1 of 3 answered')).toBeVisible()
  await page.getByRole('link', { name: 'Carry on' }).click()
  await expect(question(page, /statement 2/)).toBeFocused()
})

test('nobody can jump ahead', async ({ page }) => {
  await open(page, 'questionnaires', '/questionnaires/ryff42')
  await expect(page).toHaveURL('/questionnaires/loneliness')
})

test('a slider needs a touch before it counts', async ({ page }) => {
  await open(page, 'new', '/about-you')
  await page.getByRole('group', { name: 'How many days a week' }).getByRole('radio', { name: '3', exact: true }).check()
  await page.getByRole('group', { name: 'How many minutes' }).getByRole('radio', { name: '30', exact: true }).check()
  await page.getByRole('button', { name: 'Continue' }).click()
  await page.getByRole('link', { name: 'Start' }).click()
  await expect(question(page, /active days/)).toBeFocused()
  await expectGoodScreen(page)
  await page.keyboard.press('0')
  await expect(question(page, /fitness/)).toBeFocused()
  await expectGoodScreen(page)
  await expectFitsNarrowPhone(page)
  await page.getByRole('button', { name: 'Continue' }).click()
  await expect(page.getByText('Choose an answer to go on.')).toBeVisible()
  await page.getByRole('slider', { name: /fitness/ }).focus()
  await page.keyboard.press('ArrowRight')
  await page.getByRole('button', { name: 'Continue' }).click()
  await expect(page).toHaveURL('/questionnaires/loneliness')
})

test('answers given offline are sent later', async ({ page }) => {
  await open(page, 'questionnaires', '/questionnaires/loneliness')
  await page.route('**/api/assessments/**', (route) => route.abort())
  await answer(page, 'Mostly')
  await expect(page.getByText('You seem to be offline')).toBeVisible()
  await expect(question(page, /statement 2/)).toBeFocused()
  await answer(page, 'Mostly')
  await expect(question(page, /statement 3/)).toBeFocused()
  await answer(page, 'Mostly')
  await expect(page.getByText('so nothing is lost')).toBeVisible()
  await expect(page.getByText('Would it help to talk to someone?')).toHaveCount(0)
  await expect(page.getByRole('button', { name: 'Try again' })).toBeFocused()
  await expectGoodScreen(page)
  await page.unroute('**/api/assessments/**')
  await page.getByRole('button', { name: 'Try again' }).click()
  await expect(page).toHaveURL('/questionnaires/pss10')
})

test('an answer the backend is missing is asked again', async ({ page }) => {
  await open(page, 'high-scores', '/questionnaires/sticsa_trait')
  await expect(question(page, /statement 21/)).toBeFocused()
  await page.route('**/complete', (route) => route.fulfill({ status: 422, json: { code: 'unanswered', missing: ['sticsa_trait_4'] } }), { times: 1 })
  await answer(page, 'Option A')
  await expect(question(page, /statement 4 /)).toBeFocused()
  await answer(page, 'Option A')
  await expect(question(page, /statement 5 /)).toBeFocused()
})

test('a part finished in another window leads back to the overview', async ({ page }) => {
  await open(page, 'high-scores', '/questionnaires/sticsa_trait')
  await page.route('**/complete', (route) => route.fulfill({ status: 409, json: { code: 'not_due' } }))
  await answer(page, 'Option A')
  await expect(page).toHaveURL('/questionnaires')
})

test.describe('safety', () => {
  test('a yes shows help first, and then goes on to the plan (S1, D-35)', async ({ page }) => {
    await open(page, 'last-question', '/questionnaires/safety_question')
    await expectGoodScreen(page)
    await expectFitsNarrowPhone(page)
    await yes(page)
    await expect(page.getByRole('heading', helpTitle)).toBeFocused()
    await expect(page.getByRole('link', { name: 'Call 116 123' })).toBeVisible()
    await page.waitForLoadState('networkidle')
    await expect(page.getByRole('heading', helpTitle)).toBeVisible()
    await page.getByRole('button', { name: 'Continue' }).click()
    await expect(page).toHaveURL('/your-plan')
    await expect(page.getByRole('dialog')).toHaveCount(0)
  })

  test('a no goes straight on, and nothing is answered in advance', async ({ page }) => {
    await open(page, 'last-question', '/questionnaires/safety_question')
    await expect(page.getByRole('radio', { checked: true })).toHaveCount(0)
    await page.getByRole('button', { name: 'Continue' }).click()
    await expect(page.getByText('Choose an answer to go on.')).toBeVisible()
    await page.getByText('No', { exact: true }).click()
    await page.getByRole('button', { name: 'Continue' }).click()
    await expect(page).toHaveURL('/your-plan')
  })

  test('a yes shows help at once when the backend is slow or gone, and only once', async ({ page }) => {
    await open(page, 'last-question', '/questionnaires/safety_question')
    const waiting: Route[] = []
    await page.route('**/complete', (route) => void waiting.push(route), { times: 1 })
    await yes(page)
    await expect(page.getByRole('heading', helpTitle)).toBeFocused()
    await waiting[0]?.abort()
    await page.getByRole('button', { name: 'Continue' }).click()
    await expect(page.getByText('so nothing is lost')).toBeVisible()
    await expect(page.getByRole('radio', { name: 'Yes' })).toBeChecked()
    await expectGoodScreen(page)
    await page.getByRole('button', { name: 'Try again' }).click()
    await expect(page).toHaveURL('/your-plan')
    await expect(page.getByRole('dialog')).toHaveCount(0)
  })

  test('a high score shows help, and then the next questions (S3)', async ({ page }) => {
    await open(page, 'high-scores', '/questionnaires/sticsa_trait')
    await expect(page.getByText('Question 57 of 120')).toBeVisible()
    await answer(page, 'Option D')
    await expect(page.getByRole('heading', helpTitle)).toBeFocused()
    await page.getByRole('button', { name: 'Continue' }).click()
    await expect(page).toHaveURL('/questionnaires/mini_ipip')
    await expect(page.getByRole('button', { name: 'Start' })).toBeVisible()
    await expect(page.getByRole('dialog')).toHaveCount(0)
  })

  test('without the backend, help is offered where a high score would have shown it (D-38)', async ({ page }) => {
    await open(page, 'high-scores', '/questionnaires/sticsa_trait')
    await page.route('**/api/assessments/**', (route) => route.abort())
    await answer(page, 'Option D')
    await expect(page.getByRole('heading', { name: 'Would it help to talk to someone?' })).toBeVisible()
    await expectGoodScreen(page)
    await expectFitsNarrowPhone(page)
    await page.getByRole('button', { name: 'See who you can talk to' }).click()
    await expect(page.getByRole('link', { name: 'Call 999' })).toBeVisible()
    await page.getByRole('button', { name: 'Continue' }).click()
    await page.unroute('**/api/assessments/**')
    await page.getByRole('button', { name: 'Try again' }).click()
    await expect(page.getByRole('heading', helpTitle)).toBeVisible()
  })
})

test('a reassessment has its own introduction, and can wait', async ({ page }) => {
  await open(page, 'week-4', '/questionnaires')
  await expect(page.getByRole('heading', { level: 1, name: 'How are things now?' })).toBeVisible()
  await expect(page.getByText('36 questions')).toBeVisible()
  await expectGoodScreen(page)
  await page.getByRole('link', { name: 'Later' }).click()
  await expect(page).toHaveURL('/')
})

test('the monthly questions can end with the offer of a changed plan', async ({ page }) => {
  await open(page, 'monthly', '/questionnaires')
  await expect(page.getByRole('heading', { level: 1, name: 'A quick look back' })).toBeVisible()
  await page.getByRole('link', { name: 'Start' }).click()
  await page.getByRole('button', { name: 'Start' }).click()
  for (let number = 1; number <= 10; number++) {
    await expect(question(page, new RegExp(`statement ${number} `))).toBeFocused()
    await page.keyboard.press('1')
  }
  await expect(page).toHaveURL('/your-plan')
  await expect(page.getByRole('heading', { level: 1, name: 'A change to your plan?' })).toBeVisible()
})

test('the questions page says so when nothing is due', async ({ page }) => {
  await open(page, 'home', '/questionnaires')
  await expect(page.getByText('nothing to answer at the moment')).toBeVisible()
  await expectGoodScreen(page)
})

test.describe('help stays open until it is closed', () => {
  test('when the screen below would move on (S1)', async ({ page }) => {
    await page.clock.install()
    await open(page, 'last-question', '/questionnaires/safety_question')
    await yes(page)
    await expect(page.getByRole('heading', helpTitle)).toBeFocused()
    // Someone rings a number and comes back a minute later: the app reads its state again.
    await page.clock.runFor(60_000)
    const readAgain = page.waitForResponse('**/api/allocation')
    await page.evaluate(() => document.dispatchEvent(new Event('visibilitychange', { bubbles: true })))
    await readAgain
    await page.clock.runFor(1000)
    await expect(page.getByRole('heading', helpTitle)).toBeVisible()
    await page.getByRole('button', { name: 'Continue' }).click()
    await expect(page).toHaveURL('/your-plan')
  })

  test('when the answer is back before the screen has opened', async ({ page }) => {
    await open(page, 'last-question', '/questionnaires/safety_question')
    // The answer of the backend arrives at once, as it nearly does on a slow phone with a fast connection.
    await page.evaluate(async () => {
      const request = window.fetch
      let stored: Response | undefined
      window.fetch = async (input, init) => {
        if (!String(input).endsWith('/complete')) return request(input, init)
        stored ??= await request(input, init)
        return stored.clone()
      }
      const token = /XSRF-TOKEN=([^;]+)/.exec(document.cookie)?.[1] ?? ''
      const headers = { 'Content-Type': 'application/json', 'X-XSRF-TOKEN': decodeURIComponent(token) }
      await window.fetch('/api/assessments/questionnaires/safety_question/complete', { method: 'POST', headers, body: '{"answers":{"safety_question_1":1}}' })
    })
    await yes(page)
    await expect(page.getByRole('heading', helpTitle)).toBeFocused()
    await page.waitForLoadState('networkidle')
    await expect(page.getByRole('heading', helpTitle)).toBeVisible()
    await page.getByRole('button', { name: 'Continue' }).click()
    await expect(page).toHaveURL('/your-plan')
  })

  test('when the phone loads the page again', async ({ page }) => {
    await open(page, 'last-question', '/questionnaires/safety_question')
    const sent = page.waitForResponse('**/complete')
    await yes(page)
    await sent
    await expect(page.getByRole('heading', helpTitle)).toBeVisible()
    await page.reload()
    await page.waitForLoadState('networkidle')
    await expect(page.getByRole('heading', helpTitle)).toBeVisible()
    await page.getByRole('button', { name: 'Continue' }).click()
    await expect(page).toHaveURL('/your-plan')
  })
})

test('a no that becomes a yes while it is being sent still brings up help (S1)', async ({ page }) => {
  await open(page, 'last-question', '/questionnaires/safety_question')
  const waiting: Route[] = []
  await page.route('**/complete', (route) => void waiting.push(route), { times: 1 })
  await page.getByText('No', { exact: true }).click()
  await page.getByRole('button', { name: 'Continue' }).click()
  await expect.poll(() => waiting.length).toBe(1)
  await page.getByText('Yes', { exact: true }).click()
  await waiting[0]?.continue()
  await expect(page.getByRole('heading', helpTitle)).toBeVisible()
  await page.getByRole('button', { name: 'Continue' }).click()
  await expect(page).toHaveURL('/your-plan')
})

test('someone whose session ended is asked to sign in again', async ({ page }) => {
  await open(page, 'questionnaires', '/questionnaires/loneliness')
  await expect(question(page, /statement 1/)).toBeVisible()
  await page.route('**/api/**', (route) => route.fulfill({ status: 401 }))
  await answer(page, 'Mostly')
  await expect(page).toHaveURL('/welcome')
})

test('a reassessment without a new offer ends with a thank you', async ({ page }) => {
  await page.route('**/api/allocation', async (route) => {
    const response = await route.fetch()
    await route.fulfill({ response, json: { ...((await response.json()) as AllocationState), offer: null } })
  })
  await open(page, 'monthly', '/questionnaires/pss10')
  await page.getByRole('button', { name: 'Start' }).click()
  for (let number = 1; number <= 10; number++) {
    await expect(question(page, new RegExp(`statement ${number} `))).toBeFocused()
    await page.keyboard.press('1')
  }
  await expect(page.getByRole('heading', { level: 1, name: 'That’s everything, thank you' })).toBeVisible()
  await expect(page.getByText('Your plan stays as it is')).toBeVisible()
  await expectGoodScreen(page)
})

test('nobody is told that their plan stays when that couldn’t be read', async ({ page }) => {
  await open(page, 'monthly', '/questionnaires/pss10')
  await page.getByRole('button', { name: 'Start' }).click()
  await page.route('**/api/allocation', (route) => route.abort())
  for (let number = 1; number <= 10; number++) {
    await expect(question(page, new RegExp(`statement ${number} `))).toBeFocused()
    await page.keyboard.press('1')
  }
  await expect(page).toHaveURL('/')
})
