import { infiniteQueryOptions, MutationCache, type Query, QueryCache, QueryClient, queryOptions, useQuery, useQueryClient, type UseQueryResult } from '@tanstack/react-query'
import { useEffect } from 'react'
import { alice } from '../api/alice.ts'
import { hasCode } from '../api/client.ts'
import type { CheckinInput, Me, Session } from '../api/types.ts'
import { dayIn } from '../domain/dates.ts'
import { sendWaitingActivities } from '../domain/finishedLog.ts'
import { forgetWaiting, type Owner } from '../domain/outbox.ts'
import { type Standing, standingOf } from '../domain/standing.ts'

/**
 * Every read the app makes. Use them as `useQuery(queries.week())` and
 * `queryClient.setQueryData(queries.week().queryKey, week)` after a write that returns the new state.
 */
export const queries = {
  session: () => queryOptions({ queryKey: ['session'], queryFn: alice.session, staleTime: 5 * 60_000 }),
  /** The account whose data this tab holds, only in memory. It outlasts the session, as an open activity does. */
  person: () => queryOptions<string>({ queryKey: ['person'] }),
  me: () => queryOptions({ queryKey: ['me'], queryFn: alice.me }),
  identity: () => queryOptions({ queryKey: ['identity'], queryFn: alice.identity }),
  consents: () => queryOptions({ queryKey: ['consents'], queryFn: alice.consents }),
  due: () => queryOptions({ queryKey: ['due'], queryFn: alice.assessmentsDue }),
  questionnaire: (id: string) =>
    queryOptions({
      queryKey: ['questionnaire', id],
      queryFn: () => alice.questionnaire(id),
      // A refetch must never replace the answers someone is giving.
      staleTime: Infinity,
      gcTime: 0,
    }),
  checkins: (days = 14) => queryOptions({ queryKey: ['checkins', days], queryFn: () => alice.checkins(days) }),
  /**
   * The newest check-in of a day that the backend doesn't have yet, only in memory and never fetched. It has the moment
   * it was given: it belongs to that day, even when it is sent after midnight.
   */
  unsentCheckin: (day: string) => queryOptions<CheckinInput>({ queryKey: ['unsent-checkin', day] }),
  safetyCard: () => queryOptions({ queryKey: ['safety-card'], queryFn: alice.safetyCard }),
  allocation: () => queryOptions({ queryKey: ['allocation'], queryFn: alice.allocation }),
  copy: () => queryOptions({ queryKey: ['copy'], queryFn: alice.copy, staleTime: 60 * 60_000 }),
  week: () => queryOptions({ queryKey: ['week'], queryFn: alice.week }),
  alternatives: (slotId: string) =>
    queryOptions({ queryKey: ['alternatives', slotId], queryFn: () => alice.alternatives(slotId), gcTime: 0 }),
  activitySession: (slotId: string) =>
    queryOptions({
      queryKey: ['activity-session', slotId],
      queryFn: () => alice.activitySession(slotId),
      staleTime: Infinity,
      gcTime: 0,
    }),
  history: (limit = 20) =>
    infiniteQueryOptions({
      queryKey: ['history', limit],
      queryFn: ({ pageParam }) => alice.history({ limit, ...(pageParam === null ? {} : { before: pageParam }) }),
      initialPageParam: null as string | null,
      getNextPageParam: ({ items }) => (items.length < limit ? null : (items.at(-1)?.id ?? null)),
    }),
  // Kept for as long as the app is open, so that the suggestion is there with no network too.
  sos: () => queryOptions({ queryKey: ['sos'], queryFn: alice.sos, staleTime: 60 * 60_000, gcTime: Infinity }),
  programmes: () => queryOptions({ queryKey: ['programmes'], queryFn: alice.programmes }),
  programmeSession: (id: string, activityId?: string) =>
    queryOptions({
      queryKey: ['programme-session', id, activityId ?? null],
      queryFn: () => alice.programmeSession(id, activityId),
      staleTime: Infinity,
      gcTime: 0,
    }),
}

/**
 * All tabs of this browser share one session. When someone signs in or out in one of them, the others have to know. They
 * would go on showing the person before, and save what that person entered for the next one.
 */
const otherTabs = new BroadcastChannel('alice.session')
// oxlint-disable-next-line unicorn/require-post-message-target-origin -- only a window has a target
export const tellOtherTabs = (signedIn: boolean): void => otherTabs.postMessage(signedIn)

/** Forgets what was loaded, apart from `kept`, and what waits to be saved. */
function forgetLoaded(client: QueryClient, ...kept: string[]): void {
  client.removeQueries({ predicate: ({ queryKey }) => !kept.includes(String(queryKey[0])) })
  client.getMutationCache().clear()
}

export function createQueryClient(): QueryClient {
  /** Any call can be the one that finds out that the session ended, that the account is locked or that a new day began. */
  const onError = (error: unknown) => {
    if (hasCode(error, 'signed_out')) client.setQueryData<Session>(queries.session().queryKey, { signedIn: false })
    if (hasCode(error, 'consent_required', 'account_locked')) {
      void client.invalidateQueries({ queryKey: queries.me().queryKey })
    }
    // Midnight has passed on a page that stayed open. The new day can bring a new week, questions or an offer.
    if (hasCode(error, 'invalid_date')) void client.invalidateQueries()
  }
  /** Somebody else has signed in. Nothing may be left of the person before, not even the words in an open journal. */
  const onSuccess = (data: unknown, { queryKey }: Query<unknown, unknown>) => {
    if (queryKey[0] !== 'me') return
    const { accountId } = data as Me
    const before = client.getQueryData(queries.person().queryKey)
    if (before && before !== accountId) forgetLoaded(client, 'session', 'me')
    client.setQueryData(queries.person().queryKey, accountId)
  }
  const client: QueryClient = new QueryClient({
    queryCache: new QueryCache({ onError, onSuccess }),
    mutationCache: new MutationCache({ onError }),
    defaultOptions: {
      // The API client already repeats reads that failed on the way. Writes are never repeated on their own.
      queries: { retry: false, staleTime: 30_000, networkMode: 'always' },
      mutations: { retry: false, networkMode: 'always' },
    },
  })
  client.setQueryDefaults(['unsent-checkin'], { gcTime: Infinity })
  client.setQueryDefaults(['person'], { gcTime: Infinity })
  otherTabs.addEventListener('message', ({ data: signedIn }) => {
    // An open activity stays for now, for unsaved words in a journal. It goes when somebody else turns out to be here.
    forgetLoaded(client, 'session', 'person', 'activity-session', 'programme-session')
    // Out of date at once, so that this tab asks again who is signed in.
    client.setQueryData<Session>(queries.session().queryKey, { signedIn: false }, { updatedAt: 0 })
    if (signedIn) void client.invalidateQueries({ queryKey: queries.session().queryKey })
  })
  return client
}

/** Call after signing in, creating the account or signing out: nothing of the previous state may survive. */
export function startSession(client: QueryClient, session: Session, me?: Me): void {
  if (!session.signedIn) forgetWaiting()
  tellOtherTabs(session.signedIn)
  forgetLoaded(client, 'session')
  if (me) {
    client.setQueryData(queries.me().queryKey, me)
    client.setQueryData(queries.person().queryKey, me.accountId)
  }
  client.setQueryData(queries.session().queryKey, session)
}

const ownerOf = (session: Session | undefined, me: Me | undefined): Owner => (session?.signedIn === false ? null : session && me?.accountId)

/** Whose records may be sent from here. */
export const useOwner = (): Owner => {
  const session = useQuery(queries.session()).data
  return ownerOf(session, useQuery({ ...queries.me(), enabled: session?.signedIn === true }).data)
}
export const ownerNow = (client: QueryClient): Owner => ownerOf(client.getQueryData(queries.session().queryKey), client.getQueryData(queries.me().queryKey))

/** Activities that were finished without a connection count now, and the week and the history show them. */
export async function saveWaitingActivities(client: QueryClient): Promise<void> {
  if (!(await sendWaitingActivities(ownerNow(client)))) return
  void client.invalidateQueries({ queryKey: queries.week().queryKey })
  void client.invalidateQueries({ queryKey: ['history'] })
}

/** A screen that stays open past midnight, in the user's own time zone, moves on to the new day by itself. */
export function useNewDay(): void {
  const client = useQueryClient()
  const { today, timeZone } = useQuery(queries.me()).data ?? {}
  useEffect(() => {
    if (!today || !timeZone) return
    // The backend decides what day it is. The browser's clock only says when to ask.
    const ask = async () => {
      if (dayIn(new Date().toISOString(), timeZone) <= today) return
      const me = await client.fetchQuery({ ...queries.me(), staleTime: 0 }).catch(() => null)
      if (!me || me.today === today) return
      for (const query of [queries.checkins(), queries.week(), queries.due(), queries.programmes()]) void client.invalidateQueries({ queryKey: query.queryKey })
    }
    const timer = setInterval(() => void ask(), 20_000)
    return () => clearInterval(timer)
  }, [client, timeZone, today])
}

export type StandingState =
  | { status: 'loading' }
  | { status: 'error'; error: unknown; retry: () => void }
  | { status: 'ready'; standing: Standing; me: Me | null }

const missing = (query: UseQueryResult): boolean => query.isError && query.data === undefined

/**
 * Collects what {@link standingOf} needs, and nothing more. Once someone is known to be signed in, the rest is asked at
 * once, because every wait delays the first screen. Someone locked is refused two of the answers. That counts for
 * nothing, since only an answer that is needed can fail.
 */
export function useStanding(): StandingState {
  const session = useQuery(queries.session())
  const signedIn = session.data?.signedIn === true
  const me = useQuery({ ...queries.me(), enabled: signedIn })
  const maybeActive = signedIn && me.data?.access !== 'locked'
  const due = useQuery({ ...queries.due(), enabled: maybeActive })
  const allocation = useQuery({ ...queries.allocation(), enabled: maybeActive })

  if (session.data && !signedIn) return { status: 'ready', standing: 'signed_out', me: null }
  const active = signedIn && me.data?.access === 'active'
  const failed = (active ? [session, me, due, allocation] : signedIn ? [session, me] : [session]).find(missing)
  if (failed) {
    // All that failed, also what wasn't needed yet. Otherwise the next one would ask for another try.
    const retry = () => [session, me, due, allocation].filter(missing).forEach((query) => void query.refetch())
    return { status: 'error', error: failed.error, retry }
  }
  if (!session.data || !me.data || (active && (!due.data || !allocation.data))) return { status: 'loading' }
  return {
    status: 'ready',
    me: me.data,
    standing: standingOf({
      session: session.data,
      me: me.data,
      due: active ? (due.data ?? null) : null,
      allocation: active ? (allocation.data ?? null) : null,
    }),
  }
}
