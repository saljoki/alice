import type { Sos } from '../api/types.ts'

/**
 * Shown when the backend can't be reached or nobody is signed in, with the default suggestion of D-50.
 * The same exercises as config/catalogue/sos.yaml: change both together. A test compares them.
 */
export const sosFallback: Sos = {
  suggested: 'SOS-02',
  exercises: [
    {
      id: 'SOS-01',
      name: 'Box breathing',
      description: 'Breathe in, hold, breathe out and hold, each for the same time.',
      rhythm: [
        { label: 'Breathe in', seconds: 4 },
        { label: 'Hold', seconds: 4 },
        { label: 'Breathe out', seconds: 4 },
        { label: 'Hold', seconds: 4 },
      ],
      minutes: 3,
    },
    {
      id: 'SOS-02',
      name: 'Cyclic sighing',
      description: 'Two breaths in through your nose, then one long breath out.',
      rhythm: [
        { label: 'Breathe in', seconds: 3 },
        { label: 'And a little more', seconds: 1 },
        { label: 'Long breath out', seconds: 6 },
      ],
      minutes: 3,
    },
    {
      id: 'SOS-03',
      name: 'Resonance breathing',
      description: 'Slow, even breaths, about six a minute.',
      rhythm: [
        { label: 'Breathe in', seconds: 5 },
        { label: 'Breathe out', seconds: 5 },
      ],
      minutes: 3,
    },
  ],
}
