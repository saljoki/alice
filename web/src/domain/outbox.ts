import { ApiProblem } from '../api/client.ts'

/**
 * Small records that must reach the backend but may never delay a screen or throw. What can't be sent waits in this
 * browser and goes out later. Every entry has an ID, so the backend ignores repeats.
 */
export type Outbox<T extends { id: string }> = {
  /** Adds an entry, or replaces the one with the same ID. */
  put: (entry: T) => void
  /** Signed out: nobody to log it for, so forget what is waiting. Undefined means not known yet, for example offline. */
  send: (signedIn: boolean | undefined) => Promise<void>
}

export function outbox<T extends { id: string }>(key: string, post: (entry: T) => Promise<void>): Outbox<T> {
  const read = (): T[] => {
    try {
      const stored: unknown = JSON.parse(localStorage.getItem(key) ?? '[]')
      return Array.isArray(stored) ? (stored as T[]) : []
    } catch {
      return []
    }
  }
  const store = (entries: T[]) => {
    try {
      if (entries.length === 0) localStorage.removeItem(key)
      else localStorage.setItem(key, JSON.stringify(entries.slice(-20)))
    } catch {
      // Storage is full or blocked. What the user is doing matters more than recording it.
    }
  }
  const without = (id: string) => read().filter((entry) => entry.id !== id)

  return {
    put: (entry) => store([...without(entry.id), entry]),
    send: async (signedIn) => {
      if (signedIn === false) return store([])
      if (signedIn === undefined) return
      for (const entry of read()) {
        try {
          await post(entry)
          store(without(entry.id))
        } catch (error) {
          if (error instanceof ApiProblem && error.status >= 400 && error.status < 500) store(without(entry.id))
        }
      }
    },
  }
}
