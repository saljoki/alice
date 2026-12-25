import { alice } from '../api/alice.ts'
import type { HelpOpened } from '../api/types.ts'
import { outbox } from './outbox.ts'

/** Tells the backend that someone opened help (S4). Nothing here may ever throw or delay the screen. */
const log = outbox<HelpOpened>('alice.help-opened', (entry) => alice.helpOpened(entry))

export const sendWaitingHelpLog = log.send

export function logHelpOpened(screen: string, signedIn: boolean | undefined): void {
  if (signedIn === false) return
  try {
    log.put({ id: crypto.randomUUID(), openedAt: new Date().toISOString(), screen })
    void log.send(signedIn)
  } catch {
    // Showing help matters more than recording it.
  }
}
