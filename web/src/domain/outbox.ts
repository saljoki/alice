import { ApiProblem } from '../api/client.ts'

/** Whose browser this is: the ID of the account, null when nobody is signed in, undefined while that isn't known. */
export type Owner = string | null | undefined

/**
 * Small records that must reach the backend but may never delay a screen or throw. What can't be sent waits in this
 * browser and goes out later. Every entry has an ID, so the backend ignores repeats.
 */
export type Outbox<T extends { id: string }> = {
  /** Adds an entry, or replaces the one with the same ID. */
  put: (entry: T, owner: Owner) => void
  /** For an entry that reached the backend in another way. */
  remove: (id: string) => void
  /**
   * Sends what waits for this person and forgets what is of nobody or of somebody else. Undefined does nothing. True
   * if anything arrived.
   */
  send: (owner: Owner) => Promise<boolean>
}

/** Without an owner, it was noted before the app knew who is signed in. */
type Waiting<T> = { owner?: string; entry: T }

const keys: string[] = []

/** On signing out, nothing may stay behind. */
export function forgetWaiting(): void {
  try {
    for (const key of keys) localStorage.removeItem(key)
  } catch {
    // Without storage, nothing was kept.
  }
}

/** The session has ended, or the token for writing was out of date. That says nothing about the entry itself. */
const isRefused = (error: unknown): boolean =>
  error instanceof ApiProblem && error.status >= 400 && error.status < 500 && error.status !== 401 && error.code !== 'invalid_csrf_token'

export function outbox<T extends { id: string }>(key: string, post: (entry: T) => Promise<unknown>): Outbox<T> {
  keys.push(key)
  const read = (): Waiting<T>[] => {
    try {
      const stored: unknown = JSON.parse(localStorage.getItem(key) ?? '[]')
      return Array.isArray(stored) ? (stored as Waiting<T>[]).filter((one) => one.entry) : []
    } catch {
      return []
    }
  }
  const store = (all: Waiting<T>[]) => {
    try {
      if (all.length === 0) localStorage.removeItem(key)
      else localStorage.setItem(key, JSON.stringify(all.slice(-20)))
    } catch {
      // Storage is full or blocked. What the user is doing matters more than recording it.
    }
  }
  const without = (id: string) => read().filter(({ entry }) => entry.id !== id)

  return {
    put: (entry, owner) => store([...without(entry.id), owner ? { owner, entry } : { entry }]),
    remove: (id) => store(without(id)),
    send: async (owner) => {
      if (owner === undefined) return false
      // A session can end by itself. Then the entries wait until the same person signs in again.
      const kept = read().filter((one) => (owner === null ? one.owner !== undefined : one.owner === undefined || one.owner === owner))
      store(kept)
      if (owner === null) return false
      let arrived = false
      for (const { entry } of kept) {
        // Sent by another tab meanwhile, or forgotten because its owner has signed out.
        if (!read().some((one) => one.entry.id === entry.id)) continue
        try {
          await post(entry)
          store(without(entry.id))
          arrived = true
        } catch (error) {
          if (isRefused(error)) store(without(entry.id))
        }
      }
      return arrived
    },
  }
}
