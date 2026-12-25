import { expect, test } from '@playwright/test'
import { answerQuestionnaires, join, watchForErrors } from './support.ts'

test('someone new joins, answers everything and starts their first week', async ({ page }) => {
  const errors = watchForErrors(page)
  await join(page)
  await answerQuestionnaires(page)
  await expect(page).toHaveURL('/your-plan')
  await expect(page.getByText('3 activities a week, up to 30 minutes each')).toBeVisible()
  await page.getByRole('button', { name: 'Start this plan' }).click()
  await page.getByRole('link', { name: 'Plan', exact: true }).filter({ visible: true }).click()
  await expect(page.getByRole('heading', { level: 1 })).toBeVisible()
  expect(errors).toEqual([])
})
