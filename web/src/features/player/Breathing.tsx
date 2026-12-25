import { useEffect, useMemo, useRef } from 'react'
import type { RhythmStep } from '../../api/types.ts'
import { clockText } from '../../domain/guide.ts'
import { breathAt, phasesOf, rhythmSeconds } from '../../domain/rhythm.ts'
import { useReducedMotion } from './useReducedMotion.ts'
import type { Stopwatch } from './useStopwatch.ts'
import './player.css'

type SceneProps = { rhythm: readonly RhythmStep[]; clock?: Stopwatch; running?: boolean }

/**
 * The sun over still water rises and grows with the breath in, and sinks with the breath out.
 * With reduced motion it stands still: the words, the number and the line of phases below say the same.
 */
export function BreathScene({ rhythm, clock, running = false }: SceneProps) {
  const sun = useRef<SVGGElement>(null)
  const still = useReducedMotion()
  const phases = useMemo(() => phasesOf(rhythm), [rhythm])
  const breath = clock ? breathAt(phases, clock.elapsed / 1000) : null
  const read = clock?.read

  useEffect(() => {
    if (!read || still) return
    let frame = 0
    const draw = () => {
      sun.current?.style.setProperty('--level', String(breathAt(phases, read() / 1000)?.level ?? 0))
      if (running) frame = requestAnimationFrame(draw)
    }
    draw()
    return () => cancelAnimationFrame(frame)
  }, [phases, read, running, still])

  return (
    <div className={`breath${breath ? ' breath-on' : ''}`}>
      <svg className="breath-picture" viewBox="0 0 400 300" preserveAspectRatio="xMidYMid slice" aria-hidden="true">
        <path fill="var(--sky)" d="M-600-600h1600v1500H-600z" />
        <g ref={sun} className="breath-sun">
          <circle cx="200" cy="140" r="76" fill="var(--sun)" />
        </g>
        {breath ? (
          <text className="breath-count" x="200" y="140">
            {breath.secondsLeft}
          </text>
        ) : null}
        <path className="scene-far" d="M-600 214C-300 176-120 206-20 204c70-2 70-34 130-32 50 2 60 28 120 30 70 2 90-26 150-24 60 0 220 26 620 26v120H-600z" />
        <path fill="var(--calm)" d="M-600 212c300-10 520 4 640 1s170-12 290-7 300 8 670 0v700H-600z" />
        <path className="scene-ripple" d="M34 230h56M300 226h72M8 284h44M340 280h50" />
      </svg>
      <p className="breath-word" aria-hidden="true">
        {breath?.label}
      </p>
    </div>
  )
}

/** The rhythm in words. The current part stands out while the exercise runs. */
function RhythmLine({ rhythm, current }: { rhythm: readonly RhythmStep[]; current: number | null }) {
  return (
    <ol className="rhythm" aria-label="One round">
      {rhythm.map((step, index) => (
        <li key={`${index} ${step.label}`} className={index === current ? 'rhythm-now' : undefined}>
          {step.label}
          <span>
            {step.seconds}
            <span className="visually-hidden"> {step.seconds === 1 ? 'second' : 'seconds'}</span>
          </span>
        </li>
      ))}
    </ol>
  )
}

type Props = { rhythm: readonly RhythmStep[]; minutes: number; clock: Stopwatch; running: boolean; onEnd: () => void }

export function Breathing({ rhythm, minutes, clock, running, onEnd }: Props) {
  const phases = useMemo(() => phasesOf(rhythm), [rhythm])
  const length = rhythmSeconds(rhythm, minutes)
  const seconds = clock.elapsed / 1000
  const breath = breathAt(phases, seconds)
  const over = seconds >= length
  useEffect(() => {
    if (over) onEnd()
  }, [over, onEnd])
  return (
    <div className="stack">
      <BreathScene rhythm={rhythm} clock={clock} running={running} />
      {/* Assertive, so that each part replaces the one before and the voice stays in time. */}
      <p className="visually-hidden" role="status" aria-live="assertive">
        {running ? breath?.label : 'Paused'}
      </p>
      <RhythmLine rhythm={rhythm} current={breath?.index ?? null} />
      <TimeLeft seconds={length - seconds} />
    </div>
  )
}

export const TimeLeft = ({ seconds }: { seconds: number }) => (
  <p className="time-left soft" role="timer">
    {clockText(seconds)} left
  </p>
)
