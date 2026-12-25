import type { AllocationState, AssessmentsDue, Me, Session } from '../api/types.ts'

/** Where someone is on the way from the first visit to daily use. The only place that decides it. */
export type Standing =
  | 'signed_out'
  | 'locked'
  | 'profile_incomplete'
  | 'questionnaires_due'
  | 'offer_waiting'
  | 'home'

export type Facts = {
  session: Session
  /** Null when signed out. */
  me: Me | null
  /** Null while locked: the backend answers nothing else then. */
  due: AssessmentsDue | null
  allocation: AllocationState | null
}

export const hasCompleteProfile = (me: Me): boolean =>
  me.profile.daysPerWeek !== null &&
  me.profile.minutesPerDay !== null &&
  (!me.asks.willingToFollowPlan || me.profile.willingToFollowPlan !== null)

export function standingOf({ session, me, due, allocation }: Facts): Standing {
  if (!session.signedIn || me === null) return 'signed_out'
  if (me.access === 'locked') return 'locked'
  if (!hasCompleteProfile(me)) return 'profile_incomplete'
  // Only onboarding comes first. Later questionnaires and offers are tasks on Home (D-52, D-53).
  if (due?.occasion === 'onboarding' && due.next !== null) return 'questionnaires_due'
  if (allocation?.offer?.reason === 'first') return 'offer_waiting'
  return 'home'
}

/** Where each standing starts. */
export const startOf: Record<Standing, string> = {
  signed_out: '/welcome',
  locked: '/locked',
  profile_incomplete: '/about-you',
  questionnaires_due: '/questionnaires',
  offer_waiting: '/your-plan',
  home: '/',
}

type Rule = { path: RegExp; allow: readonly Standing[] }

/** First match wins. Help and SOS aren't here: they are open to everyone, always. */
const rules: readonly Rule[] = [
  { path: /^\/(welcome|join|sign-in)$/, allow: ['signed_out'] },
  { path: /^\/locked$/, allow: ['locked'] },
  // Leaving or changing consent is possible from the first day. A locked user does both on /locked.
  {
    path: /^\/settings\/(privacy|account)$/,
    allow: ['profile_incomplete', 'questionnaires_due', 'offer_waiting', 'home'],
  },
  { path: /^\/about-you$/, allow: ['profile_incomplete', 'questionnaires_due', 'home'] },
  { path: /^\/questionnaires(\/|$)/, allow: ['questionnaires_due', 'home'] },
  { path: /^\/your-plan$/, allow: ['offer_waiting', 'home'] },
  { path: /^\//, allow: ['home'] },
]

export const isOpenToAll = (path: string): boolean => path === '/help' || path === '/sos'

/** Null when the user may stay on this path, otherwise where to send them. */
export function redirectFor(standing: Standing, path: string): string | null {
  if (isOpenToAll(path)) return null
  const allowed = rules.find((rule) => rule.path.test(path))?.allow ?? []
  return allowed.includes(standing) ? null : startOf[standing]
}

/** The names the backend accepts for "where was this opened from". */
export type EntryScreen =
  | 'home'
  | 'plan'
  | 'session'
  | 'history'
  | 'programme'
  | 'onboarding'
  | 'settings'
  | 'help'

export function entryScreenOf(path: string): EntryScreen {
  if (/\/session(\/|$)|^\/programme\/sessions\//.test(path)) return 'session'
  switch (path.split('/')[1]) {
    case '':
      return 'home'
    case 'plan':
      return 'plan'
    case 'history':
      return 'history'
    case 'programme':
      return 'programme'
    case 'settings':
    case 'locked':
      return 'settings'
    case 'help':
      return 'help'
    default:
      return 'onboarding'
  }
}
