import { expect, test } from '@playwright/test'
import { open } from './support.ts'

test.beforeEach(({ page }) => open(page, 'home', '/kit'))

test('a slider has no answer until it is touched (D-60)', async ({ page }) => {
  const stress = page.getByRole('slider', { name: 'Stress' })
  await expect(stress).toHaveAttribute('aria-valuetext', 'Not answered yet')
  await stress.focus()
  await expect(stress).toHaveAttribute('aria-valuetext', 'Not answered yet')
})

test('a slider works with the keyboard', async ({ page }) => {
  const stress = page.getByRole('slider', { name: 'Stress' })
  await stress.focus()
  await page.keyboard.press('ArrowRight')
  await expect(stress).toHaveAttribute('aria-valuetext', '5 of 10')
  await page.keyboard.press('ArrowRight')
  await expect(stress).toHaveAttribute('aria-valuetext', '6 of 10')
  await page.keyboard.press('Home')
  await expect(stress).toHaveAttribute('aria-valuetext', '0 of 10')
})

test('one tap answers, also exactly in the middle and at the end', async ({ page }) => {
  const stress = page.getByRole('slider', { name: 'Stress' })
  await stress.scrollIntoViewIfNeeded()
  await stress.click()
  await expect(stress).toHaveAttribute('aria-valuetext', '5 of 10')
  await stress.click({ position: { x: 4, y: 20 } })
  await expect(stress).toHaveAttribute('aria-valuetext', '0 of 10')
})
