import { expect, type Page, test } from '@playwright/test'
import { newUser, slotsOf, watchForErrors } from './support.ts'

const title = (page: Page) => page.getByRole('heading', { level: 1 })

test('every screen survives a reload', async ({ page }) => {
  const errors = watchForErrors(page)
  await newUser(page)
  const [slot] = await slotsOf(page)
  const screens = [
    '/', '/plan', `/plan/${slot!.id}/swap`, `/plan/${slot!.id}/session`, '/history', '/settings', '/settings/plan', '/settings/account', '/settings/privacy',
    '/questionnaires', '/your-plan', '/programme', '/help', '/sos', '/privacy', '/terms', '/support', '/account-deletion', '/nothing-here',
  ]
  for (const path of screens) {
    await page.goto(path)
    await expect(title(page), path).toBeVisible()
    await expect(page.getByText('Loading', { exact: true }), path).toHaveCount(0)
    const words = await title(page).innerText()
    await page.reload()
    await expect(title(page), path).toHaveText(words)
    await expect(page, path).toHaveURL(path === '/programme' ? /\/(programme)?$/ : path)
    await expect(page.getByText('didn’t work just now'), path).toHaveCount(0)
  }
  expect(errors).toEqual([])
})

test('the back button goes back one step at a time', async ({ page }) => {
  const errors = watchForErrors(page)
  await newUser(page)
  const [slot] = await slotsOf(page)
  await page.goto('/')
  await page.getByRole('link', { name: 'Swap or skip an activity' }).click()
  await page.getByRole('link', { name: `Open ${slot!.activity.name}` }).click()
  await page.getByRole('link', { name: /^SOS/ }).click()
  await expect(page.getByRole('heading', { name: 'Take a moment' })).toBeVisible()
  await page.getByRole('dialog').getByRole('link', { name: 'I need more help' }).click()
  await expect(page.getByRole('heading', { name: 'Talk to someone' })).toBeVisible()
  await page.goBack()
  await expect(title(page)).toHaveText(slot!.activity.name)
  await page.goBack()
  await expect(title(page)).toHaveText('Your week')
  await page.goBack()
  await expect(page.getByRole('heading', { name: 'How is today?' })).toBeVisible()
  await page.goForward()
  await expect(title(page)).toHaveText('Your week')
  expect(errors).toEqual([])
})

const consentsAndBack = async (someone: Page, path: string) => {
  await someone.goto('/')
  await expect(someone).toHaveURL(path)
  await someone.getByRole('link', { name: 'Privacy and consent' }).click()
  await expect(someone.getByRole('button', { name: 'Withdraw Use of my health information' })).toBeVisible()
  await someone.getByRole('link', { name: 'Home', exact: true }).click()
  await expect(someone).toHaveURL(path)
}

test('consent can be changed at every step of joining', async ({ page, browser }) => {
  await newUser(page, { until: 'profile' })
  await consentsAndBack(page, '/about-you')
  const others = await Promise.all((['questions', 'offer'] as const).map(async (until) => {
    const other = await (await browser.newContext()).newPage()
    await newUser(other, { until })
    return other
  }))
  await consentsAndBack(others[0]!, '/questionnaires')
  await consentsAndBack(others[1]!, '/your-plan')
  for (const other of others) await other.context().close()
})
