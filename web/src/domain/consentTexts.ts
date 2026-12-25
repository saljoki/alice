import bundled from '../generated/consents.json' with { type: 'json' }
import type { ConsentText } from './content.ts'

/**
 * What the web app asks for. Reminders aren't part of it, because only the mobile app will send any (D-20). It asks for
 * them itself: the text is in config/consents.yaml, and the API takes the answer at sign-up or later.
 */
export const consentTexts = (bundled as ConsentText[]).filter((one) => one.type !== 'reminders')
