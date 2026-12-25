import type { LifeArea, ProgrammeProgress, Programmes, ProgrammeSession } from '../api/types.ts'
import { longDay } from './dates.ts'

type Week = ProgrammeProgress['weeks'][number]

/** What can be chosen for each kind of programme: only the core sessions, or all of them (R07, R22). */
export const sessionChoices = { calm: [3, 4, 5], 'add-on': [1, 2] } as const satisfies Record<string, readonly number[]>
export type ProgrammeKind = keyof typeof sessionChoices

export const weekOf = (programme: ProgrammeProgress): Week | undefined =>
  programme.weeks.find((week) => week.number === programme.currentWeek)

export const nextSession = (programme: ProgrammeProgress): ProgrammeSession | undefined =>
  [...(weekOf(programme)?.sessions ?? []), ...programme.weeks.flatMap((week) => week.sessions)].find((session) => session.state === 'open')

/** Counts against the number the user chose. Extra sessions are welcome, so doing more raises the count with it. */
function sessionCount(week: Week, { sessionsPerWeek }: ProgrammeProgress): { done: number; planned: number } {
  const done = week.sessions.filter((session) => session.state === 'done').length
  return { done, planned: Math.min(week.sessions.length, Math.max(sessionsPerWeek, done)) }
}

export function sessionsText(week: Week, programme: ProgrammeProgress): string {
  const { done, planned } = sessionCount(week, programme)
  return `${done} of ${planned} sessions done`
}

/** Says when something opens, and never that someone is late: weeks wait for the user. */
export function weekStateText(week: Week, programme: ProgrammeProgress, today: string): string {
  const { done, planned } = sessionCount(week, programme)
  const count = sessionsText(week, programme)
  if (week.state === 'done') return done === planned ? 'Done' : `Done, ${count}`
  if (week.state === 'open') return count
  if (done > 0) return count
  if (week.opensOn !== null && week.opensOn > today) return `Opens on ${longDay(week.opensOn)}`
  if (programme.status === 'paused') return 'Here when you come back'
  return week.number === 1 ? 'Not open yet' : `Opens after week ${week.number - 1}`
}

/** Where a session belongs, for the line above its heading. */
export function placeOf(programmes: Programmes | undefined, sessionId: string): { programme: ProgrammeProgress; week: Week } | null {
  for (const programme of [programmes?.calm, programmes?.addOn]) {
    const week = programme?.weeks.find((one) => one.sessions.some((session) => session.id === sessionId))
    if (programme && week) return { programme, week }
  }
  return null
}

/** Alice's own question (M10), asked at the start and at the end of an add-on. */
export const areaQuestions: Record<LifeArea, string> = {
  money: 'How much is money weighing on you at the moment?',
  work: 'How much is work or job security weighing on you at the moment?',
  uncertainty: 'How much is not knowing what comes next weighing on you at the moment?',
  health: 'How much are worries about your health weighing on you at the moment?',
  other: 'How much is this worry weighing on you at the moment?',
}
