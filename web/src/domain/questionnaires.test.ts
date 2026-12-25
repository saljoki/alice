import { expect, it } from 'vitest'
import type { AssessmentsDue, Questionnaire } from '../api/types.ts'
import { hasCode } from '../api/client.ts'
import { aboutHowLong, afterCompleting, answeredElsewhere, firstUnanswered, offersHelpWhenUnsent, saysYes, within } from './questionnaires.ts'

const questionnaire = (id: string, scale: Questionnaire['scale']): Questionnaire => ({
  id,
  version: '1',
  title: 'Title',
  instruction: '',
  recall: null,
  draftWording: true,
  items: [{ id: 'q1', text: 'One' }, { id: 'q2', text: 'Two' }],
  scale,
  answers: {},
  expiresAt: null,
})
const choice: Questionnaire['scale'] = { type: 'choice', options: [{ value: 0, label: 'No' }, { value: 1, label: 'Yes' }] }

const due: AssessmentsDue = {
  occasion: 'onboarding',
  questionnaires: [
    { id: 'a', title: 'A', itemCount: 3, answered: 3, status: 'done' },
    { id: 'b', title: 'B', itemCount: 10, answered: 9, status: 'in_progress' },
    { id: 'c', title: 'C', itemCount: 1, answered: 0, status: 'not_started' },
  ],
  itemsTotal: 14,
  itemsAnswered: 12,
  next: 'b',
}

it('resumes at the first question without an answer, and 0 counts as an answer', () => {
  expect(firstUnanswered(questionnaire('a', choice), {})).toBe(0)
  expect(firstUnanswered(questionnaire('a', choice), { q1: 0 })).toBe(1)
  expect(firstUnanswered(questionnaire('a', choice), { q1: 0, q2: 1 })).toBe(-1)
})

it('counts questions over all questionnaires of the day', () => {
  expect(answeredElsewhere(due, 'b')).toBe(3)
  const next = afterCompleting(due, 'b', 'c')
  expect(next).toMatchObject({ next: 'c', itemsAnswered: 13, itemsTotal: 14 })
  expect(answeredElsewhere(next, 'c')).toBe(13)
})

it('counts the same as the overview when an earlier part is asked again (D-42)', () => {
  const again: AssessmentsDue = {
    ...due,
    questionnaires: due.questionnaires.map((one) => (one.id === 'a' ? { ...one, answered: 0, status: 'not_started' } : { ...one, answered: one.itemCount, status: 'done' })),
    itemsAnswered: 11,
    next: 'a',
  }
  expect(answeredElsewhere(again, 'a')).toBe(again.itemsAnswered)
})

it.each([
  [1, 'a minute or two'],
  [10, 'a minute or two'],
  [36, 'about 5 minutes'],
  [120, 'about 15 minutes'],
])('says how long %i questions take', (questions, expected) => expect(aboutHowLong(questions)).toBe(expected))

it('knows a yes only from a yes or no question (S1)', () => {
  expect(saysYes(questionnaire('safety_question', { type: 'yes_no' }), { q1: 1 })).toBe(true)
  expect(saysYes(questionnaire('safety_question', { type: 'yes_no' }), { q1: 0 })).toBe(false)
  expect(saysYes(questionnaire('a', choice), { q1: 1 })).toBe(false)
})

it('offers help without the backend only where the backend would have checked (S1, S3)', () => {
  expect(offersHelpWhenUnsent(questionnaire('pss10', choice))).toBe(true)
  expect(offersHelpWhenUnsent(questionnaire('sticsa_trait', choice))).toBe(true)
  expect(offersHelpWhenUnsent(questionnaire('safety_question', { type: 'yes_no' }))).toBe(true)
  expect(offersHelpWhenUnsent(questionnaire('fitness', choice))).toBe(false)
})

it('treats a hanging connection like none', async () => {
  await expect(within(5, new Promise(() => {}))).rejects.toSatisfy((error) => hasCode(error, 'offline'))
  await expect(within(1000, Promise.resolve('there'))).resolves.toBe('there')
})
