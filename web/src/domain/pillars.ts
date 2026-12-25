import type { Pillar } from '../api/types.ts'

export const pillarNames: Record<Pillar, string> = { move: 'Move', connect: 'Connect', calm: 'Calm' }
export const pillars: readonly Pillar[] = ['move', 'connect', 'calm']
