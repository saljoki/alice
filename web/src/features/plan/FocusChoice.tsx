import type { Pillar } from '../../api/types.ts'
import { focusChoices, type FocusId } from '../../domain/focusAreas.ts'
import { ChoiceList, PillarLabel } from '../../ui/index.ts'
import './focus.css'

const hints: Record<FocusId, string> = {
  move: 'More movement in your week, such as walks.',
  connect: 'Feeling closer to other people.',
  'move+connect': 'A bit of each.',
  calm: 'Room to breathe and unwind.',
}

export const FocusAreas = ({ areas }: { areas: readonly Pillar[] }) => (
  <span className="focus-areas">
    {areas.map((area) => (
      <PillarLabel key={area} pillar={area} />
    ))}
  </span>
)

type Props = { value: FocusId | null; onChange: (value: FocusId) => void; error?: string | null }

export const FocusChoice = ({ value, onChange, error = null }: Props) => (
  <ChoiceList
    legend="What would you like to focus on?"
    hint="Every plan has some calm in it, whatever you choose."
    error={error}
    options={focusChoices.map(({ id, areas }) => ({ value: id, label: <FocusAreas areas={areas} />, hint: hints[id] }))}
    value={value}
    onChange={onChange}
  />
)
