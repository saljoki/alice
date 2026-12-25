import { alice } from '../api/alice.ts'
import type { SosUse } from '../api/types.ts'
import { outbox } from './outbox.ts'

/**
 * Each use of an SOS exercise. It is noted when the exercise ends and again with the rating afterwards, and sent when
 * the user moves on: the backend keeps the first version it gets.
 */
const log = outbox<SosUse>('alice.sos-uses', (use) => alice.sosUsed(use))

export const sendWaitingSosLog = log.send

export function noteSosUse(use: SosUse, signedIn: boolean | undefined): void {
  if (signedIn !== false) log.put(use)
}
