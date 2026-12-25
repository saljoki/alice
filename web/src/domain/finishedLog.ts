import { alice } from '../api/alice.ts'
import type { SlotCompletion } from '../api/types.ts'
import { outbox, type Owner } from './outbox.ts'

/**
 * Activities that were finished and may not have reached the backend. Each is noted before it is saved, so that it
 * counts even if the page is closed first. Only what the backend gets too is kept, never what someone wrote (D-23).
 */
const log = outbox<{ id: string; slotId: string; completion: SlotCompletion }>('alice.finished-activities', ({ slotId, completion }) =>
  alice.completeSlot(slotId, completion),
)

export const sendWaitingActivities = log.send
export const forgetFinished = log.remove

export function noteFinished(slotId: string, completion: SlotCompletion, owner: Owner): void {
  log.put({ id: completion.completionId, slotId, completion }, owner)
}
