import type { Sos } from '../api/types.ts'
import bundled from '../generated/sos.json' with { type: 'json' }

/** Shown when the backend can't be reached or nobody is signed in, with the default suggestion of D-50. */
export const sosFallback = bundled as Sos
