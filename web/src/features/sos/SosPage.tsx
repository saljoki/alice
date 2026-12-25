import { useQuery } from '@tanstack/react-query'
import { type RefObject, useCallback, useEffect, useRef, useState } from 'react'
import { useLocation, useNavigate } from 'react-router'
import type { SosExercise, SosUse } from '../../api/types.ts'
import { type OverlayState, useScreenBelow } from '../../app/controls.tsx'
import { Page } from '../../app/Page.tsx'
import { recordEvent } from '../../domain/events.ts'
import { minutesText } from '../../domain/guide.ts'
import { rhythmSeconds } from '../../domain/rhythm.ts'
import { sosFallback } from '../../domain/sosFallback.ts'
import { noteSosUse, sendWaitingSosLog } from '../../domain/sosLog.ts'
import { entryScreenOf } from '../../domain/standing.ts'
import { queries, useOwner } from '../../queries/queries.ts'
import { Button, ChoiceList, Slider } from '../../ui/index.ts'
import { Breathing, BreathScene } from '../player/Breathing.tsx'
import { useStopwatch } from '../player/useStopwatch.ts'
import { useTopOf } from '../player/useTopOf.ts'
import { useWakeLock } from '../player/useWakeLock.ts'

/** The same question before and after. Both can be left out. */
const Feeling = ({ label, value, onChange }: { label: string; value: number | null; onChange: (value: number) => void }) => (
  <Slider label={label} hint="Only if you want to." minLabel="None at all" maxLabel="As much as it gets" value={value} onChange={onChange} />
)

/** `secondsRef` lets the page read the time when it is closed halfway: that counts as a use too. */
type RunProps = { exercise: SosExercise; secondsRef: RefObject<() => number>; onEnd: () => void }

function Run({ exercise, secondsRef, onEnd }: RunProps) {
  const [paused, setPaused] = useState(false)
  const clock = useStopwatch(!paused)
  useWakeLock(!paused)
  const { read } = clock
  useEffect(() => {
    // A phone that sleeps notices the end late. That time isn't part of the exercise.
    secondsRef.current = () => Math.min(rhythmSeconds(exercise.rhythm, exercise.minutes), Math.round(read() / 1000))
  }, [exercise, read, secondsRef])
  return (
    <>
      <Breathing rhythm={exercise.rhythm} minutes={exercise.minutes} clock={clock} running={!paused} onEnd={onEnd} />
      <div className="row sos-moves">
        <Button variant="secondary" onClick={() => setPaused(!paused)}>
          {paused ? 'Carry on' : 'Pause'}
        </Button>
        <Button variant="secondary" onClick={onEnd}>
          Stop here
        </Button>
      </div>
    </>
  )
}

/** Works signed out and with no network too, with the exercises that come with the app. */
export function SosPage() {
  const session = useQuery(queries.session()).data
  const signedIn = session?.signedIn
  const owner = useOwner()
  const entryScreen = entryScreenOf(useScreenBelow())
  const navigate = useNavigate()
  const openedOnTop = Boolean((useLocation().state as OverlayState | null)?.background)
  const answer = useQuery({ ...queries.sos(), enabled: signedIn === true })
  // The suggestion says something about whoever was signed in, so it goes with the session.
  const { suggested, exercises } = (signedIn ? answer.data : null) ?? sosFallback

  const [chosen, setChosen] = useState<string | null>(null)
  const [stage, setStage] = useState<'choose' | 'run' | 'after'>('choose')
  useTopOf(stage)
  const [before, setBefore] = useState<number | null>(null)
  const [use, setUse] = useState<SosUse | null>(null)
  const exercise = exercises.find((one) => one.id === (chosen ?? suggested)) ?? exercises[0]!

  // Someone can sign out in another tab, and somebody else can sign in. What the first one felt isn't for them.
  const [person, setPerson] = useState(owner)
  if (person !== owner) {
    setPerson(owner)
    if (person) {
      setBefore(null)
      setUse((mine) => mine && { ...mine, before: null, after: null })
    }
  }

  const opened = useRef(false)
  useEffect(() => {
    if (opened.current || signedIn !== true) return
    opened.current = true
    recordEvent('sos_opened', { entry_screen: entryScreen })
  }, [entryScreen, signedIn])

  /** Leaving this screen, whichever way, sends what was noted. */
  const running = useRef<SosUse | null>(null)
  const secondsRef = useRef(() => 0)
  const ownerNow = useRef(owner)
  useEffect(() => {
    ownerNow.current = owner
  }, [owner])
  const startedBy = useRef(owner)
  const note = useCallback((done: SosUse) => {
    // Unless somebody else has signed in since: it isn't theirs.
    if (startedBy.current === undefined || startedBy.current === ownerNow.current) noteSosUse(done, ownerNow.current)
  }, [])
  useEffect(() => {
    const noteRunning = () => {
      if (running.current) note({ ...running.current, durationSeconds: secondsRef.current() })
    }
    // A closed tab can't send any more. The note waits for the next visit.
    window.addEventListener('pagehide', noteRunning)
    return () => {
      window.removeEventListener('pagehide', noteRunning)
      noteRunning()
      running.current = null
      void sendWaitingSosLog(ownerNow.current)
    }
  }, [note])

  const start = () => {
    startedBy.current = owner
    running.current = {
      id: crypto.randomUUID(),
      exerciseId: exercise.id,
      durationSeconds: 0,
      before,
      after: null,
      usedAt: new Date().toISOString(),
      entryScreen,
    }
    // So that a late answer of the backend can't change the exercise halfway.
    setChosen(exercise.id)
    setStage('run')
  }
  const end = useCallback(() => {
    if (!running.current) return
    const done = { ...running.current, durationSeconds: secondsRef.current() }
    running.current = null
    note(done)
    setUse(done)
    setStage('after')
  }, [note])
  const rateAfter = (after: number) => {
    if (!use) return
    const rated = { ...use, after }
    note(rated)
    setUse(rated)
  }
  const again = () => {
    void sendWaitingSosLog(owner)
    setBefore(use?.after ?? null)
    setUse(null)
    setStage('choose')
  }

  if (stage === 'run') {
    return (
      <Page key={stage} title={exercise.name}>
        <Run exercise={exercise} secondsRef={secondsRef} onEnd={end} />
      </Page>
    )
  }
  if (stage === 'after') {
    return (
      <Page key={stage} title="How do you feel now?">
        <Feeling label="Stress right now" value={use?.after ?? null} onChange={rateAfter} />
        <p>You can stay with your breath a little longer, or go back to what you were doing.</p>
        <div className="row">
          <Button onClick={() => void (openedOnTop ? navigate(-1) : navigate('/'))}>Go back</Button>
          <Button variant="secondary" onClick={again}>
            Do another one
          </Button>
        </div>
      </Page>
    )
  }
  return (
    <Page key={stage} title="Take a moment">
      <div className="stack">
        <BreathScene rhythm={exercise.rhythm} />
        <div>
          <h2>{exercise.name}</h2>
          <p>{exercise.description}</p>
        </div>
        <Button wide onClick={start}>
          Start, {minutesText(exercise.minutes)}
        </Button>
      </div>
      <Feeling label="Stress before you start" value={before} onChange={setBefore} />
      <ChoiceList
        legend="Pick another exercise"
        options={exercises.map((one) => ({ value: one.id, label: one.name, hint: one.description }))}
        value={exercise.id}
        onChange={setChosen}
      />
    </Page>
  )
}
