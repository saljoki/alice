import { expect, type Page } from '@playwright/test'
import type { AssessmentsDue, Questionnaire } from '../src/api/types.ts'

/** Calls the API as the signed-in user of the page. */
export async function call<R = void>(page: Page, method: 'GET' | 'POST' | 'PUT', path: string, data?: unknown): Promise<R> {
  const token = (await page.context().cookies()).find(({ name }) => name === 'XSRF-TOKEN')?.value ?? ''
  const answer = await page.request.fetch(path, { method, headers: { 'X-XSRF-TOKEN': token }, ...(data === undefined ? {} : { data }) })
  expect(answer.ok(), `${method} ${path}`).toBe(true)
  return (answer.headers()['content-type']?.includes('json') ? await answer.json() : undefined) as R
}

/** Answers everything without looking at the screens, which the journey does. */
export async function answerAll(page: Page): Promise<void> {
  for (;;) {
    const { next } = await call<AssessmentsDue>(page, 'GET', '/api/assessments/due')
    if (next === null) return
    const { items, scale } = await call<Questionnaire>(page, 'GET', `/api/assessments/questionnaires/${next}`)
    const answer = scale.type === 'choice' ? (scale.options[1]?.value ?? 0) : scale.type === 'slider' ? scale.min + 2 : 0
    const answers = Object.fromEntries(items.map(({ id }) => [id, answer]))
    await call(page, 'POST', `/api/assessments/questionnaires/${next}/complete`, { answers })
  }
}
