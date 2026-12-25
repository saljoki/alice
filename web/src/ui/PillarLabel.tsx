import type { Pillar } from '../api/types.ts'
import { pillarNames } from '../domain/pillars.ts'
import { PillarIcon } from './icons.tsx'

/** The pillar's icon with its name. The colour is never the only sign. */
export function PillarLabel({ pillar, size = 28 }: { pillar: Pillar; size?: number }) {
  return (
    <span className={`pillar pillar-${pillar}`}>
      <PillarIcon pillar={pillar} size={size} />
      {pillarNames[pillar]}
    </span>
  )
}
