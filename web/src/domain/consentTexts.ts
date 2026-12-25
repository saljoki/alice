import bundled from '../generated/consents.json' with { type: 'json' }
import type { ConsentText } from './content.ts'

export const consentTexts = bundled as ConsentText[]
