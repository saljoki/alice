import { ApiProblem } from '../api/client.ts'
import type { Answers, AssessmentsDue, Questionnaire } from '../api/types.ts'

/** From this length on, a questionnaire gets a first page with its instruction. Shorter ones show it with the question. */
const longFrom = 4
export const isLong = (questionnaire: Questionnaire): boolean => questionnaire.items.length >= longFrom

/** The first question without an answer, or -1 when all have one. */
export const firstUnanswered = ({ items }: Questionnaire, answers: Answers): number =>
  items.findIndex((item) => answers[item.id] === undefined)

/**
 * How many questions of today are answered outside this questionnaire. A part can be asked again when later ones are
 * done already, so its place in the list doesn't say that.
 */
export const answeredElsewhere = (due: AssessmentsDue, id: string): number =>
  due.questionnaires.filter((one) => one.id !== id).reduce((sum, one) => sum + one.answered, 0)

/** What the backend will answer after this one is complete, so that nobody waits for it between two questionnaires. */
export function afterCompleting(due: AssessmentsDue, id: string, next: string | null): AssessmentsDue {
  const questionnaires = due.questionnaires.map((one) =>
    one.id === id ? { ...one, answered: one.itemCount, status: 'done' as const } : one,
  )
  return { ...due, questionnaires, itemsAnswered: questionnaires.reduce((sum, one) => sum + one.answered, 0), next }
}

/** Our own estimate: about eight seconds a question, in steps of five minutes. */
const secondsPerQuestion = 8
export function aboutHowLong(questions: number): string {
  const minutes = (questions * secondsPerQuestion) / 60
  return minutes < 3 ? 'a minute or two' : `about ${Math.max(5, 5 * Math.round(minutes / 5))} minutes`
}

/** A Yes to the safety question brings up help at once, without waiting for the backend (S1). */
export const saysYes = ({ scale }: Questionnaire, answers: Answers): boolean =>
  scale.type === 'yes_no' && Object.values(answers).includes(1)

/** The backend checks these for S3. When it can't be reached, help is offered anyway (D-38). */
const checkedForHighScores: ReadonlySet<string> = new Set(['pss10', 'sticsa_trait'])
export const offersHelpWhenUnsent = ({ id, scale }: Questionnaire): boolean =>
  scale.type === 'yes_no' || checkedForHighScores.has(id)

/** A connection that hangs is the same as none: the user gets an answer after this long, and can try again. */
export async function within<T>(milliseconds: number, work: Promise<T>): Promise<T> {
  let timer: ReturnType<typeof setTimeout> | undefined
  const tooLate = new Promise<never>((_, reject) => {
    timer = setTimeout(() => reject(new ApiProblem(0, 'offline')), milliseconds)
  })
  try {
    return await Promise.race([work, tooLate])
  } finally {
    clearTimeout(timer)
  }
}
