import type { UseQueryResult } from '@tanstack/react-query'
import type { ReactNode } from 'react'
import { ApiProblem, hasCode } from '../api/client.ts'
import { Button } from './Button.tsx'
import { Status } from './Status.tsx'

/** Shown only when an answer takes longer than about half a second. */
export const Loading = ({ label = 'Loading' }: { label?: string }) => (
  <div className="loading" role="status">
    <svg viewBox="0 0 72 28" aria-hidden="true">
      <path fill="var(--line)" d="M0 28C12 27 16 6 30 6s16 14 24 22z" />
      <path fill="var(--line-strong)" d="M34 28c2-10 9-15 17-15s15 5 17 15z" />
    </svg>
    {label}
  </div>
)

/** The words for a failed call. Say what the user can do, never what went wrong inside. */
export function problemText(error: unknown): string {
  if (hasCode(error, 'offline')) return 'You seem to be offline. Check your connection, then try again.'
  if (hasCode(error, 'too_many_requests')) return 'That was a lot of tries in a short time. Wait a few minutes, then try again.'
  if (hasCode(error, 'not_found')) return 'This is no longer here. It may have changed in another window.'
  if (error instanceof ApiProblem && error.status === 409) return 'This has changed in the meantime, maybe in another window. Have another look at it.'
  return 'That didn’t work just now. Try again in a moment.'
}

export const Failed = ({ error, onRetry }: { error: unknown; onRetry?: () => void }) => (
  <Status tone="error">
    <p>{problemText(error)}</p>
    {onRetry ? (
      <div>
        <Button variant="secondary" onClick={onRetry}>
          Try again
        </Button>
      </div>
    ) : null}
  </Status>
)

type Props<T> = { query: UseQueryResult<T>; loading?: string; children: (data: T) => ReactNode }

/** Loading, failed or there: `<Loaded query={useQuery(queries.week())}>{(week) => …}</Loaded>` */
export function Loaded<T>({ query, loading, children }: Props<T>) {
  if (query.data !== undefined) return <>{children(query.data)}</>
  if (query.isError) return <Failed error={query.error} onRetry={() => void query.refetch()} />
  return <Loading label={loading} />
}
