import { useEffect, useRef, useState } from 'react'
import type { ActivitySession } from '../../api/types.ts'
import { stepAt, stepStart } from '../../domain/guide.ts'
import { Button, Progress } from '../../ui/index.ts'
import { TimeLeft } from './Breathing.tsx'
import { chime } from './chime.ts'
import type { Stopwatch } from './useStopwatch.ts'

type Props = { session: Pick<ActivitySession, 'steps' | 'version'>; clock: Stopwatch; sound: boolean; onEnd: () => void }

/** One step at a time. It moves on by itself, and Back and Next move the time along with the step. */
export function Guided({ session: { steps, version }, clock, sound, onEnd }: Props) {
  /** Seconds that the user jumped ahead or went back. */
  const [jumped, setJumped] = useState(0)
  const total = version.minutes * 60
  const seconds = Math.max(0, clock.elapsed / 1000 + jumped)
  const step = stepAt(seconds, total, steps.length)
  const over = seconds >= total
  const last = step === steps.length - 1
  const shown = useRef(step)

  useEffect(() => {
    if (sound && step !== shown.current) chime()
    shown.current = step
  }, [sound, step])
  useEffect(() => {
    if (!over) return
    if (sound) chime()
    onEnd()
  }, [over, onEnd, sound])

  // Measured against the time on the screen, so that the step changes at once and a second press counts too.
  const go = (index: number) => setJumped(stepStart(index, total, steps.length) - clock.elapsed / 1000)
  return (
    <div className="stack">
      <div className="guide">
        <p className="guide-step" role="status">
          <span key={step}>{steps[step]}</span>
        </p>
      </div>
      <Progress done={step + 1} total={steps.length} label={`Step ${step + 1} of ${steps.length}`} />
      <div className="player-moves">
        <Button variant="secondary" disabled={step === 0} onClick={() => go(step - 1)}>
          Back
        </Button>
        <TimeLeft seconds={total - seconds} />
        <Button variant="secondary" onClick={() => (last ? onEnd() : go(step + 1))}>
          {last ? 'Finish' : 'Next'}
        </Button>
      </div>
    </div>
  )
}
