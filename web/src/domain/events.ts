import { alice } from '../api/alice.ts'
import type { EntryScreen } from './standing.ts'

/** The usage events that only the client can see. The backend records all others itself. */
type ClientEvents = {
  sos_opened: { entry_screen: EntryScreen }
  activity_started: { activity_id: string }
  session_started: { session_id: string }
}

/** Sent once and forgotten: a lost one costs a number in a report, nothing else. */
export function recordEvent<N extends keyof ClientEvents>(name: N, properties: ClientEvents[N]): void {
  alice
    .recordEvents([{ id: crypto.randomUUID(), name, occurredAt: new Date().toISOString(), properties }])
    .catch(() => undefined)
}
