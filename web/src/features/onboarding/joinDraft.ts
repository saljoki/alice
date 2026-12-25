import type { ConsentDecision } from '../../api/types.ts'
import { consentTexts } from '../../domain/consentTexts.ts'

/** What someone entered before there is an account. It stays in this browser tab until the account exists (D-31). */
export type JoinDraft = {
  consents?: ConsentDecision[]
  birthYear?: number
  turned18?: boolean
  email?: string
  /** The address is confirmed: a new account needs no second code. */
  signupToken?: string
  /** Every address that a code was asked for. Even if asking failed, it may have reached the server. */
  sent?: string[]
}

const key = 'alice.join'

/**
 * Kept in the tab, because phones often reload a page after someone looked up the code in another app. That can also load
 * a new version of Alice: an agreement to an older wording doesn't count then.
 */
export function readDraft(): JoinDraft {
  try {
    const { consents, ...rest } = JSON.parse(sessionStorage.getItem(key) ?? '{}') as JoinDraft
    const current = consentTexts.every(({ type, version }) => consents?.some((one) => one.type === type && one.wordingVersion === version))
    return consents && current ? { ...rest, consents } : rest
  } catch {
    return {}
  }
}

export function keepDraft(draft: JoinDraft): void {
  try {
    sessionStorage.setItem(key, JSON.stringify(draft))
  } catch {
    // Without storage the steps still work, as long as the page isn't reloaded.
  }
}

/** Call before asking for a code. */
export const withSent = (draft: JoinDraft, address: string): JoinDraft => ({ ...draft, sent: [...new Set([...(draft.sent ?? []), address])] })

export function forgetDraft(): void {
  try {
    sessionStorage.removeItem(key)
  } catch {
    // Nothing was kept.
  }
}

export type JoinStep = 'consent' | 'birth-year' | 'turned-18' | 'too-young' | 'email' | 'code'
const steps: readonly string[] = ['consent', 'birth-year', 'turned-18', 'too-young', 'email', 'code'] satisfies JoinStep[]

/** The step from the address, or the last one that has what it needs. Nobody gets to the email without an age. */
export function reachableStep(wanted: string | null, draft: JoinDraft): JoinStep {
  const step = steps.includes(wanted ?? '') ? (wanted as JoinStep) : 'consent'
  if (step === 'too-young' || step === 'consent') return step
  if (!draft.consents) return 'consent'
  if (step === 'birth-year' || draft.birthYear === undefined) return 'birth-year'
  if (step === 'turned-18') return step
  if (draft.turned18 === undefined) return 'birth-year'
  return step === 'code' && !draft.email ? 'email' : step
}
