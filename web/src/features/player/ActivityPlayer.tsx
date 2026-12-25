import { useQuery } from '@tanstack/react-query'
import { type FormEvent, type ReactNode, useCallback, useState } from 'react'
import type { ActivitySession } from '../../api/types.ts'
import { useCovered } from '../../app/controls.tsx'
import { Page } from '../../app/Page.tsx'
import { recordEvent } from '../../domain/events.ts'
import { clockText, minutesText } from '../../domain/guide.ts'
import { rhythmSeconds } from '../../domain/rhythm.ts'
import { sosFallback } from '../../domain/sosFallback.ts'
import { queries } from '../../queries/queries.ts'
import { Button, Checkbox, LinkButton, PillarLabel, Status, TextField } from '../../ui/index.ts'
import { ActivityPicture } from './ActivityPicture.tsx'
import { Breathing } from './Breathing.tsx'
import { prepareChime } from './chime.ts'
import { Guided } from './Guided.tsx'
import { JournalFields, KeepWords, LeaveGuard, useJournal } from './Journal.tsx'
import { StopDialog } from './StopDialog.tsx'
import { useStopwatch } from './useStopwatch.ts'
import { useTopOf } from './useTopOf.ts'
import { useWakeLock } from './useWakeLock.ts'
import './player.css'

export type Playable = Omit<ActivitySession, 'slotId'>
export type Finished = { durationSeconds: number; minutesWalked?: number }

type Props = {
  session: Playable
  onFinished: (finished: Finished) => void
  /** The user stopped, or switched to something else. The activity stays planned. */
  onStopped: (durationSeconds: number) => void
  /** Where "Back" and "End here" lead. */
  exit: { to: string; label: string }
  /** Shown once it is finished: saving, rating and the way on. */
  children: ReactNode
}

type Stage = 'ready' | 'playing' | 'minutes' | 'finished' | 'walk' | 'breathe' | 'switched'

const startLabels: Record<Playable['activity']['kind'], string> = {
  guided: 'Start',
  breathing: 'Start',
  journal: 'Start writing',
  away: 'Start',
  learn: 'Start reading',
}

const Steps = ({ steps }: { steps: readonly string[] }) => (
  <ol className="steps">
    {steps.map((step) => (
      <li key={step}>{step}</li>
    ))}
  </ol>
)

/** Counts up and never down: there is no target (MOV-05). */
const TimeSoFar = ({ seconds }: { seconds: number }) => (
  <p className="time-so-far" role="timer">
    {clockText(seconds)}
    <span className="small soft">so far</span>
  </p>
)

/** Plays one activity of any kind, from "ready" to "finished". It doesn't know where the activity comes from. */
export function ActivityPlayer({ session, onFinished, onStopped, exit, children }: Props) {
  const { activity, version, steps, prompts, rhythm, disclaimer, draftContent } = session
  const { kind } = activity
  const today = useQuery(queries.me()).data?.today
  const covered = useCovered()
  const [stage, setStage] = useState<Stage>('ready')
  useTopOf(stage)
  const [paused, setPaused] = useState(false)
  const [sound, setSound] = useState(!version.eyesOpen)
  const [minutes, setMinutes] = useState('')
  const [minutesError, setMinutesError] = useState<string | null>(null)
  const [switchedAt, setSwitchedAt] = useState(0)

  const outside = kind === 'away' ? stage === 'playing' : stage === 'walk'
  // Help on top of the screen stops the time, except for a walk: people keep walking.
  const running = (stage === 'playing' || stage === 'walk' || stage === 'breathe') && !paused && (outside || !covered)
  const clock = useStopwatch(running)
  useWakeLock(running && !outside)
  const journal = useJournal(activity.name, kind === 'journal' ? prompts : [])

  const finish = useCallback(
    (finished: Finished) => {
      setStage('finished')
      onFinished(finished)
    },
    [onFinished],
  )
  const { read } = clock
  // A phone that sleeps notices the end late. That time isn't part of the activity.
  const longest = kind === 'breathing' ? rhythmSeconds(rhythm, version.minutes) : kind === 'guided' ? version.minutes * 60 : 24 * 3600
  const secondsNow = useCallback(() => Math.min(longest, Math.round(read() / 1000)), [longest, read])
  const finishNow = useCallback(() => finish({ durationSeconds: secondsNow() }), [finish, secondsNow])
  const endSwitched = useCallback(() => setStage('switched'), [])

  const start = () => {
    if (kind === 'guided' && sound) prepareChime()
    recordEvent('activity_started', { activity_id: activity.id })
    setStage('playing')
  }
  const askMinutes = (known: boolean) => {
    setMinutes(known ? String(Math.max(1, Math.round(clock.read() / 60_000))) : '')
    setStage('minutes')
  }
  const saveMinutes = (event: FormEvent) => {
    event.preventDefault()
    const count = Number(minutes)
    if (!/^\d+$/.test(minutes.trim()) || count < 1 || count > 1440) {
      setMinutesError('Enter whole minutes, for example 15.')
      return
    }
    finish({ durationSeconds: count * 60, ...(activity.pillars.includes('move') ? { minutesWalked: count } : {}) })
  }
  const switchTo = (next: 'walk' | 'breathe') => {
    onStopped(secondsNow())
    setSwitchedAt(clock.read() / 1000)
    setPaused(false)
    setStage(next)
  }
  // The other timer starts at zero, on the same stopwatch.
  const sinceSwitch = {
    elapsed: Math.max(0, clock.elapsed - switchedAt * 1000),
    read: useCallback(() => Math.max(0, read() - switchedAt * 1000), [read, switchedAt]),
  }
  const { suggested, exercises } = useQuery(queries.sos()).data ?? sosFallback
  const breathing = exercises.find((one) => one.id === suggested) ?? sosFallback.exercises[1]!

  const stop = (
    <div className="player-stop">
      <Button variant="quiet" onClick={() => setPaused(true)}>
        Pause or stop
      </Button>
    </div>
  )
  const canSwitch = stage === 'playing'
  const dialog = paused ? (
    <StopDialog
      onWalk={canSwitch && activity.id !== 'MOV-05' ? () => switchTo('walk') : null}
      onBreathe={canSwitch && kind !== 'breathing' ? () => switchTo('breathe') : null}
      onCarryOn={() => setPaused(false)}
      onEnd={() => {
        if (canSwitch) onStopped(secondsNow())
        setPaused(false)
        setStage('switched')
      }}
    />
  ) : null

  const page = () => {
    switch (stage) {
      case 'ready':
        return (
          <Page key={stage} title={activity.name}>
            <div className="stack">
              {today ? <ActivityPicture activity={activity} today={today} /> : null}
              <div className="row">
                {activity.pillars.map((pillar) => (
                  <PillarLabel key={pillar} pillar={pillar} />
                ))}
                <span className="soft small">{kind === 'away' ? `About ${minutesText(version.minutes)}` : minutesText(version.minutes)}</span>
              </div>
              <p className="lead">{activity.summary}</p>
            </div>
            {kind === 'learn' || kind === 'guided' ? null : <Steps steps={steps} />}
            {kind === 'journal' ? <p>What you write stays on this page. Alice doesn’t save it or send it anywhere.</p> : null}
            {kind === 'guided' ? (
              <Checkbox
                label="Play a soft sound at each new step"
                hint="So that you can close your eyes in between."
                checked={sound}
                onChange={setSound}
              />
            ) : null}
            {disclaimer ? <p className="small soft">{disclaimer}</p> : null}
            <div className="row activity-ways">
              <Button onClick={start}>{startLabels[kind]}</Button>
              {kind === 'away' ? (
                <Button variant="secondary" onClick={() => askMinutes(false)}>
                  I’ve already done it
                </Button>
              ) : null}
              <LinkButton variant="quiet" to={exit.to}>
                {exit.label}
              </LinkButton>
            </div>
            {draftContent ? (
              <Status tone="draft">
                <p className="small">These words are a first draft. They are still being checked.</p>
              </Status>
            ) : null}
          </Page>
        )
      case 'playing':
        return (
          <Page key={stage} title={activity.name}>
            {kind === 'guided' ? <Guided session={session} clock={clock} sound={sound} onEnd={finishNow} /> : null}
            {kind === 'breathing' ? <Breathing rhythm={rhythm} minutes={version.minutes} clock={clock} running={running} onEnd={finishNow} /> : null}
            {kind === 'journal' ? (
              <>
                <JournalFields journal={journal} />
                <KeepWords journal={journal} name={activity.name} />
                <Button onClick={finishNow}>I’ve finished writing</Button>
              </>
            ) : null}
            {kind === 'learn' ? (
              <>
                <div className="stack lesson">
                  {steps.map((paragraph) => (
                    <p key={paragraph}>{paragraph}</p>
                  ))}
                </div>
                <Button onClick={finishNow}>I’ve read this</Button>
              </>
            ) : null}
            {kind === 'away' ? (
              <>
                <TimeSoFar seconds={clock.elapsed / 1000} />
                <Steps steps={steps} />
                <Button onClick={() => askMinutes(true)}>I’m back</Button>
              </>
            ) : null}
            {stop}
          </Page>
        )
      case 'minutes':
        return (
          <Page key={stage} title="Welcome back">
            <form className="stack" onSubmit={saveMinutes} noValidate>
              <TextField
                label={activity.pillars.includes('move') ? 'How many minutes did you walk?' : 'About how many minutes was it?'}
                hint="A rough guess is fine."
                width="short"
                inputMode="numeric"
                autoComplete="off"
                value={minutes}
                error={minutesError}
                onChange={(event) => {
                  setMinutes(event.target.value)
                  setMinutesError(null)
                }}
              />
              <div className="row">
                <Button type="submit">Save</Button>
              </div>
            </form>
          </Page>
        )
      case 'finished':
        return (
          <Page key={stage} title="All done">
            {kind === 'journal' ? <KeepWords journal={journal} name={activity.name} /> : null}
            {children}
          </Page>
        )
      case 'walk':
        return (
          <Page key={stage} title="Just walk">
            <p className="lead">Go wherever suits you, as far or as near as you like. Turn back whenever you want to.</p>
            <TimeSoFar seconds={sinceSwitch.elapsed / 1000} />
            <Button onClick={endSwitched}>I’m back</Button>
            {stop}
          </Page>
        )
      case 'breathe':
        return (
          <Page key={stage} title={breathing.name}>
            <p>Keep your eyes open if you like, and breathe as softly as feels good.</p>
            <Breathing rhythm={breathing.rhythm} minutes={breathing.minutes} clock={sinceSwitch} running={running} onEnd={endSwitched} />
            {stop}
          </Page>
        )
      case 'switched':
        return (
          <Page key={stage} title="That’s fine for today">
            <p className="lead">You listened to what you needed. {activity.name} is still here if you want to come back to it.</p>
            {kind === 'journal' ? <KeepWords journal={journal} name={activity.name} /> : null}
            <div className="row">
              <LinkButton to={exit.to}>{exit.label}</LinkButton>
            </div>
          </Page>
        )
    }
  }
  return (
    <>
      {page()}
      {dialog}
      {kind === 'journal' ? <LeaveGuard journal={journal} /> : null}
    </>
  )
}
