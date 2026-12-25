import type { ReactNode } from 'react'
import { OverlayLink } from '../../app/controls.tsx'
import { Button, Dialog, HelpIcon, PillarIcon } from '../../ui/index.ts'

type Props = {
  /** What the user can switch to. The current activity isn't offered again. */
  onWalk: (() => void) | null
  onBreathe: (() => void) | null
  onCarryOn: () => void
  onEnd: () => void
}

const Way = ({ icon, name, hint, onClick }: { icon: ReactNode; name: string; hint: string; onClick: () => void }) => (
  <li>
    <button type="button" className="way" onClick={onClick}>
      {icon}
      <span>
        <span className="way-name">{name}</span>
        <span className="small soft">{hint}</span>
      </span>
    </button>
  </li>
)

/** The stop control (D-59): pauses first, then offers something else, an end or more help. */
export function StopDialog({ onWalk, onBreathe, onCarryOn, onEnd }: Props) {
  return (
    <Dialog
      title="Paused"
      onClose={onCarryOn}
      actions={
        <>
          <Button onClick={onCarryOn}>Carry on</Button>
          <Button variant="secondary" onClick={onEnd}>
            End here
          </Button>
        </>
      }
    >
      <p>Take all the time you need. If this doesn’t feel right today, you can switch or stop.</p>
      <ul className="ways">
        {onWalk ? <Way icon={<PillarIcon pillar="move" size={36} />} name="Just walk instead" hint="Any distance, any pace" onClick={onWalk} /> : null}
        {onBreathe ? <Way icon={<PillarIcon pillar="calm" size={36} />} name="A breathing timer instead" hint="A few minutes, eyes open" onClick={onBreathe} /> : null}
        <li>
          <OverlayLink to="/help" className="way way-help">
            <HelpIcon size={28} />
            <span>
              <span className="way-name">Talk to someone</span>
              <span className="small">See who is there for you</span>
            </span>
          </OverlayLink>
        </li>
      </ul>
    </Dialog>
  )
}
