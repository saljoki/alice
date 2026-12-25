import { useQuery } from '@tanstack/react-query'
import neutral from '../generated/texts.json' with { type: 'json' }
import { queries } from './queries.ts'

/** Texts that vary by tone (R18, D-56). The neutral wording comes with the app, so that nothing waits for them. */
export function useText(): (id: keyof typeof neutral) => string {
  const copy = useQuery(queries.copy()).data
  return (id) => copy?.[id] ?? neutral[id]
}
