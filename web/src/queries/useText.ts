import { useQuery } from '@tanstack/react-query'
import { queries } from './queries.ts'

/** Texts that vary by tone (R18, D-56). The neutral wording comes with the app, so that nothing waits for them. */
const neutral = {
  'home.greeting': 'Hello. It’s good to see you.',
  'checkin.done': 'Thanks for checking in.',
  'activity.done': 'Nicely done. That’s one more for this week.',
  'activity.skipped': 'That’s fine. This one is off your list for the week.',
  'week.complete': 'You’ve done everything you planned this week. Enjoy it.',
  'reassessment.intro': 'A few weeks have gone by, so we’d like to ask some questions again and check that your plan still suits you.',
} as const

export function useText(): (id: keyof typeof neutral) => string {
  const copy = useQuery(queries.copy()).data
  return (id) => copy?.[id] ?? neutral[id]
}
