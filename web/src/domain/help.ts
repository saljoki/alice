import type { HelpContent } from '../api/types.ts'
import bundled from '../generated/safety.json' with { type: 'json' }

/** The help texts this release was built with. Always there, also with no network. */
export const helpContent = bundled as HelpContent
