import { expect, type Page } from '@playwright/test'

/** Everything the page or the backend got wrong during a journey. */
export function watchForErrors(page: Page): string[] {
  const errors: string[] = []
  page.on('pageerror', (error) => errors.push(`page: ${error.message}`))
  page.on('console', (message) => {
    if (message.type() === 'error') errors.push(`console: ${message.text()} ${message.location().url}`)
  })
  page.on('response', (response) => {
    if (response.status() >= 400) errors.push(`${response.status()} ${response.request().method()} ${new URL(response.url()).pathname}`)
  })
  return errors
}

export const newEmail = () => `someone-${crypto.randomUUID().slice(0, 8)}@example.com`

export async function codeFor(page: Page, email: string): Promise<string> {
  let code = ''
  await expect(async () => {
    const mails = JSON.stringify(await (await page.request.get(`/local/emails?to=${email}`)).json())
    code = [...mails.matchAll(/\b\d{6}\b/g)].at(-1)?.[0] ?? ''
    expect(code).not.toBe('')
  }).toPass()
  return code
}

/** From the welcome screen to the first questionnaire. */
export async function join(page: Page, email = newEmail()): Promise<string> {
  await page.goto('/')
  await page.getByRole('link', { name: 'Get started' }).click()
  await page.getByText('Use of my data to run Alice').click()
  await page.getByText('Use of my health information').click()
  await page.getByRole('button', { name: 'Continue' }).click()
  await page.getByLabel('Year of birth').fill('1990')
  await page.getByRole('button', { name: 'Continue' }).click()
  await page.getByLabel('Email address').fill(email)
  await page.getByRole('button', { name: 'Send me a code' }).click()
  await expect(page.getByRole('heading', { name: 'Check your email' })).toBeVisible()
  await page.getByLabel('Code').fill(await codeFor(page, email))
  await expect(page).toHaveURL('/about-you')
  await page.getByRole('group', { name: 'How many days a week' }).getByRole('radio', { name: '4', exact: true }).check()
  await page.getByRole('group', { name: 'How many minutes' }).getByRole('radio', { name: '30', exact: true }).check()
  await page.getByRole('button', { name: 'Continue' }).click()
  await expect(page).toHaveURL('/questionnaires')
  return email
}

/** Answers what is asked now. `choose` picks the number of an answer, from 1; sliders move that many steps from the left. */
export async function answerQuestionnaires(page: Page, choose: (question: string) => number = () => 2): Promise<void> {
  const main = page.locator('main')
  const asked = () => new URL(page.url()).pathname.startsWith('/questionnaires')
  // The address, the number of the question and its title. The rest of the screen also changes while someone answers.
  const place = async () => `${page.url()} ${(await main.innerText()).match(/Question \d+ of \d+/)} ${await page.getByRole('heading').allInnerTexts()}`
  while (asked()) {
    const before = await place()
    const start = page.getByRole('link', { name: /^(Start|Carry on)$/ }).or(page.getByRole('button', { name: 'Start', exact: true }))
    const slider = page.getByRole('slider')
    const radios = page.getByRole('radio')
    if (await start.isVisible()) {
      await start.click()
    } else if (await slider.first().isVisible()) {
      for (const one of await slider.all()) {
        await one.press('Home')
        for (let step = 0; step < choose(before); step++) await one.press('ArrowRight')
      }
      await page.getByRole('button', { name: /^(Next|Continue|Finish)$/ }).click()
    } else if (await radios.first().isVisible()) {
      await radios.nth(choose(before) - 1).check({ force: true })
      await page.getByRole('button', { name: /^(Next|Continue|Finish)$/ }).click()
    } else {
      await page.keyboard.press(String(choose(before)))
    }
    await expect(async () => expect(await place()).not.toBe(before)).toPass({ timeout: 8000, intervals: [30] })
  }
}
