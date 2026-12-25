import { notifyManager, useMutation, useQueryClient } from '@tanstack/react-query'
import { useId, useState } from 'react'
import { Link, useNavigate } from 'react-router'
import { alice } from '../../api/alice.ts'
import type { ProgrammeProgress, ProgrammeSession, ProgrammeUpdate } from '../../api/types.ts'
import { moveOn } from '../../app/controls.tsx'
import { focusHeading } from '../../app/focusHeading.ts'
import { longDay } from '../../domain/dates.ts'
import { nextSession, type ProgrammeKind, sessionChoices, sessionsText, weekOf, weekStateText } from '../../domain/programme.ts'
import { queries } from '../../queries/queries.ts'
import { Button, ChoiceList, Dialog, DoneIcon, LinkButton, problemText, Status } from '../../ui/index.ts'
import { SteppingStones } from './SteppingStones.tsx'

type Props = { programme: ProgrammeProgress; kind: ProgrammeKind; today: string }

const sessionPath = (session: ProgrammeSession) => `/programme/sessions/${encodeURIComponent(session.id)}`

function useProgrammeChange(kind: ProgrammeKind) {
  const client = useQueryClient()
  return useMutation({
    // One after another, so that the last of several quick changes is the one that stays.
    scope: { id: 'programme' },
    mutationFn: (update: ProgrammeUpdate) => alice.updateProgramme(kind, update),
    onSuccess: ({ programmes }, update) => {
      client.setQueryData(queries.programmes().queryKey, programmes)
      if (update.status) focusHeading()
    },
  })
}

/** Choosing another plan sets the programme aside, and choosing it again picks it up where it was. */
function usePlanChange() {
  const client = useQueryClient()
  const navigate = useNavigate()
  return useMutation({
    mutationFn: (plan: 'flexible' | 'calm') => alice.changePlan({ plan }),
    onSuccess: async ({ current }) => {
      client.setQueryData(queries.allocation().queryKey, (before) => ({ offer: before?.offer ?? null, current }))
      await Promise.all([queries.week(), queries.programmes()].map((query) => client.invalidateQueries({ queryKey: query.queryKey })))
      if (current.plan === 'calm') focusHeading()
      else await moveOn(() => navigate('/plan', { state: { message: 'This is your flexible week. Your place in the programme is kept.' } }))
    },
  })
}

/** What to do next, in one place. */
function Now({ programme, kind, today }: Props) {
  const week = weekOf(programme)
  const change = useProgrammeChange(kind)
  if (!week) return null
  const next = nextSession(programme)
  const following = programme.weeks.find((one) => one.state === 'locked' && one.opensOn !== null && one.opensOn > today)
  if (programme.status === 'paused') {
    return (
      <>
        <h2>Paused for now</h2>
        <p>Take all the time you need. Everything you’ve done is kept, and week {week.number} is here when you come back.</p>
        {change.isError ? <Status tone="error">{problemText(change.error)}</Status> : null}
        <div>
          <Button busy={change.isPending} onClick={() => change.mutate({ status: 'active' })}>
            Carry on with week {week.number}
          </Button>
        </div>
      </>
    )
  }
  return (
    <>
      <div>
        <h2>{week.theme}</h2>
        <p className="soft">
          Week {week.number} of {programme.weeks.length}, {sessionsText(week, programme)}
        </p>
      </div>
      {next ? (
        <div>
          <LinkButton to={sessionPath(next)}>Open “{next.title}”</LinkButton>
        </div>
      ) : null}
      {week.state === 'done' && following ? (
        <p>
          {next ? 'You’ve done the core of this week, and the rest is there if you fancy it.' : 'That’s everything for this week.'} Week {following.number} opens on{' '}
          {longDay(following.opensOn ?? today)}.
        </p>
      ) : null}
    </>
  )
}

function Finished({ kind }: Pick<Props, 'kind'>) {
  const change = useProgrammeChange(kind)
  const plan = usePlanChange()
  if (kind === 'add-on') {
    return (
      <>
        <h2>You’ve come to the end</h2>
        <p>Every session stays open, so you can go back to the ones that helped.</p>
      </>
    )
  }
  const error = change.error ?? plan.error
  return (
    <>
      <h2>You’ve come to the end of the eight weeks</h2>
      <p>Every session stays open. You could go on with a flexible week, with some of the practices you now know, or walk through the programme once more.</p>
      {error ? <Status tone="error">{problemText(error)}</Status> : null}
      <div className="row">
        <Button busy={plan.isPending} onClick={() => plan.mutate('flexible')}>
          Go on with a flexible week
        </Button>
        <Button variant="secondary" busy={change.isPending} onClick={() => change.mutate({ status: 'active' })}>
          Start again from week 1
        </Button>
      </div>
    </>
  )
}

function SessionRow({ session }: { session: ProgrammeSession }) {
  return (
    <li className="programme-session">
      <div>
        {session.state === 'locked' ? <span className="programme-later">{session.title}</span> : <Link to={sessionPath(session)}>{session.title}</Link>}
        <p className="small soft">
          {session.minutes} minutes{session.core ? '' : ', if you like'}
        </p>
      </div>
      {session.state === 'done' ? (
        <span className="programme-done">
          <DoneIcon size={20} /> Done
        </span>
      ) : session.state === 'locked' ? (
        <span className="small soft">Later</span>
      ) : null}
    </li>
  )
}

function Weeks({ programme, today }: Pick<Props, 'programme' | 'today'>) {
  return (
    <ol className="programme-weeks">
      {programme.weeks.map((week) => (
        <li key={week.number}>
          <details open={week.number === programme.currentWeek && programme.status !== 'finished'}>
            <summary>
              <span className={`programme-number programme-number-${week.state}`}>
                <span className="visually-hidden">Week </span>
                {week.number}
              </span>
              <span>
                <span className="programme-theme">{week.theme}</span>
                <span className="small soft">{weekStateText(week, programme, today)}</span>
              </span>
            </summary>
            <ul className="programme-sessions">
              {week.sessions.map((session) => (
                <SessionRow key={session.id} session={session} />
              ))}
            </ul>
          </details>
        </li>
      ))}
    </ol>
  )
}

const paceHints: Record<ProgrammeKind, string> = {
  calm: 'Three are the core of each week. The others are extra. You can change this in any week.',
  'add-on': 'With one a week it takes eight weeks, with two it takes four.',
}

/** Null when there is nothing to choose: a paused add-on is carried on at the top of the page. */
function breakText(kind: ProgrammeKind, paused: boolean): { title: string; text: string } | null {
  if (kind === 'add-on') return paused ? null : { title: 'Need a break?', text: 'You can pause for as long as you like. Your place is kept.' }
  return paused
    ? { title: 'Rather something else?', text: 'You can go back to a flexible week. Your place in the programme is kept.' }
    : { title: 'Need a break, or something else?', text: 'You can pause for as long as you like, or go back to a flexible week. Either way, your place is kept.' }
}

function Fit({ programme, kind }: Props) {
  const change = useProgrammeChange(kind)
  const plan = usePlanChange()
  const [leaving, setLeaving] = useState(false)
  // Shows the choice at once. After the answer, what the backend keeps counts again.
  const [chosen, setChosen] = useState<number | null>(null)
  const error = change.error ?? plan.error
  const aBreak = breakText(kind, programme.status === 'paused')
  return (
    <>
      <ChoiceList
        legend="Sessions a week"
        hint={paceHints[kind]}
        layout="row"
        options={sessionChoices[kind].map((value) => ({ value, label: String(value) }))}
        value={chosen ?? programme.sessionsPerWeek}
        onChange={(sessionsPerWeek) => {
          setChosen(sessionsPerWeek)
          // In line behind the new data. Otherwise the old choice can come back for a moment. A newer choice stays.
          const answered = () => setChosen((now) => (now === sessionsPerWeek ? null : now))
          change.mutate({ sessionsPerWeek }, { onSettled: () => notifyManager.schedule(answered) })
        }}
      />
      {change.isSuccess && change.variables.sessionsPerWeek ? (
        <Status tone="success">
          <p>Saved. What you’ve done stays.</p>
        </Status>
      ) : null}
      {error ? <Status tone="error">{problemText(error)}</Status> : null}
      {aBreak ? (
        <div className="stack stack-s">
          <h3>{aBreak.title}</h3>
          <p>{aBreak.text}</p>
        </div>
      ) : null}
      <div className="row">
        {programme.status === 'active' ? (
          <Button variant="secondary" busy={change.isPending} onClick={() => change.mutate({ status: 'paused' })}>
            Pause
          </Button>
        ) : null}
        {kind === 'calm' ? (
          <Button variant="secondary" busy={plan.isPending} onClick={() => setLeaving(true)}>
            Change to a flexible week
          </Button>
        ) : null}
      </div>
      {leaving ? (
        <Dialog
          title="Change to a flexible week?"
          onClose={() => setLeaving(false)}
          actions={
            <>
              <Button onClick={() => setLeaving(false)}>Stay with the programme</Button>
              <Button
                variant="secondary"
                onClick={() => {
                  setLeaving(false)
                  plan.mutate('flexible')
                }}
              >
                Change to a flexible week
              </Button>
            </>
          }
        >
          <p>You’ll have a few activities a week that you can swap or skip. What you’ve done in the programme is kept, and you can pick it up again whenever you like.</p>
        </Dialog>
      ) : null}
    </>
  )
}

/** One programme, whichever kind: where you are, what comes next, every week, and how to make it fit. */
export function Programme(props: Props & { heading?: string | undefined }) {
  const { programme, heading } = props
  const id = useId()
  const finished = programme.status === 'finished'
  return (
    <div className="programme">
      {heading ? <h2>{heading}</h2> : null}
      <section className="programme-now" aria-label="Where you are">
        <div className="programme-picture">
          <SteppingStones weeks={programme.weeks} currentWeek={programme.currentWeek} />
        </div>
        <div className="programme-text stack">{finished ? <Finished kind={props.kind} /> : <Now {...props} />}</div>
      </section>
      <div className="programme-parts">
        <section className="stack" aria-labelledby={`${id}-weeks`}>
          <h2 id={`${id}-weeks`}>All {programme.weeks.length} weeks</h2>
          <Weeks {...props} />
        </section>
        {finished ? null : (
          <section className="programme-fit" aria-labelledby={`${id}-fit`}>
            <h2 id={`${id}-fit`}>Make it fit</h2>
            <Fit {...props} />
          </section>
        )}
      </div>
    </div>
  )
}

/** Someone who left the programme for a flexible week or for no plan at all, halfway or at the end. */
export function SetAside({ programme, onFlexibleWeek }: { programme: ProgrammeProgress; onFlexibleWeek: boolean }) {
  const plan = usePlanChange()
  const finished = programme.status === 'finished'
  return (
    <section className="card stack" aria-labelledby="aside">
      <h2 id="aside">{finished ? 'You’ve been all the way through' : 'Your place is kept'}</h2>
      <p>
        {onFlexibleWeek ? 'You’re on a flexible week at the moment.' : 'You’re going without a plan at the moment.'}{' '}
        {finished
          ? `If you’d like to do the ${programme.title} once more, it starts again from week 1.`
          : `If you’d like to go on with the ${programme.title}, you carry on in week ${programme.currentWeek}, with everything you’ve done.`}
      </p>
      {plan.isError ? <Status tone="error">{problemText(plan.error)}</Status> : null}
      <div>
        <Button busy={plan.isPending} onClick={() => plan.mutate('calm')}>
          {finished ? 'Start it again' : 'Go back to the programme'}
        </Button>
      </div>
    </section>
  )
}
