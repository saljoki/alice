import { expect, test } from '@playwright/test'
import { expectFitsNarrowPhone, expectGoodScreen, open } from './support.ts'

const pages: [path: string, title: string, draft: boolean][] = [
  ['/privacy', 'Privacy notice', true],
  ['/terms', 'Terms of use', true],
  ['/exercise', 'Exercise and your health', true],
  ['/support', 'Support', false],
  ['/account-deletion', 'Deleting your account', true],
]
for (const [path, title, draft] of pages) {
  test(`${path} can be read by anyone and ${draft ? 'is marked as a draft' : 'leads to help'}`, async ({ page }) => {
    for (const preset of ['signed-out', 'deletion', 'home'] as const) {
      await open(page, preset, path)
      await expect(page).toHaveURL(path)
      await expect(page.getByRole('heading', { level: 1, name: title })).toBeVisible()
    }
    await expect(page.getByText('This is a draft.')).toHaveCount(draft ? 1 : 0)
    await expectGoodScreen(page)
    await expectFitsNarrowPhone(page)
  })
}

test('the first screen and the consent step link to the notices', async ({ page }) => {
  await open(page, 'signed-out')
  await page.getByRole('link', { name: 'Privacy notice' }).click()
  await expect(page.getByRole('heading', { level: 1, name: 'Privacy notice' })).toBeFocused()
  await page.goto('/join')
  await page.getByRole('link', { name: 'terms of use' }).click()
  await expect(page.getByRole('heading', { level: 1, name: 'Terms of use' })).toBeVisible()
  await page.goBack()
  await expect(page).toHaveURL('/join')
})

test('support opens the people to talk to on top', async ({ page }) => {
  await open(page, 'signed-out', '/support')
  await page.getByRole('link', { name: 'See who you can talk to' }).click()
  await expect(page.getByRole('link', { name: 'Call 116 123' })).toBeVisible()
  await page.getByRole('button', { name: 'Close' }).click()
  await expect(page).toHaveURL('/support')
})
