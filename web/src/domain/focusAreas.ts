import type { Pillar } from '../api/types.ts'

/** The mixes a weekly plan is made for (D-46). Move and Connect can share a week, and Calm is part of every one. */
export const focusChoices = [
  { id: 'move', areas: ['move'] },
  { id: 'connect', areas: ['connect'] },
  { id: 'move+connect', areas: ['move', 'connect'] },
  { id: 'calm', areas: ['calm'] },
] as const satisfies readonly { id: string; areas: readonly Pillar[] }[]

export type FocusId = (typeof focusChoices)[number]['id']

export const focusIdOf = (areas: readonly Pillar[]): FocusId | null => {
  const wanted = areas.toSorted().join()
  return focusChoices.find((choice) => choice.areas.toSorted().join() === wanted)?.id ?? null
}

export const areasOf = (id: FocusId): Pillar[] => [...(focusChoices.find((choice) => choice.id === id)?.areas ?? [])]
