import { useQuery } from '@tanstack/react-query'
import { useCallback, useEffect, useState } from 'react'
import { useParams } from 'react-router'
import { hasCode } from '../../api/client.ts'
import type { LifeArea, ProgrammeSessionDetail } from '../../api/types.ts'
import { Page } from '../../app/Page.tsx'
import { recordEvent } from '../../domain/events.ts'
import { minutesText } from '../../domain/guide.ts'
import { areaQuestions, placeOf } from '../../domain/programme.ts'
import { queries } from '../../queries/queries.ts'
import { Button, ChoiceList, FieldError, LinkButton, Loaded, Slider, Status } from '../../ui/index.ts'
import { ActivityPlayer, type Finished } from '../player/ActivityPlayer.tsx'
import { Finish } from './Finish.tsx'
import './programme.css'

/** The backend refuses more than a day, which a page left open overnight and longer would reach. */
const longest = 24 * 60 * 60

const back = { to: '/programme', label: 'Back to the programme' }

/** One rating at the start and one at the end of an add-on (M10). It can be left out. */
function AreaRating({ area, onDone }: { area: LifeArea; onDone: (value: number | null) => void }) {
  const [value, setValue] = useState<number | null>(null)
  const [missing, setMissing] = useState(false)
  return (
    <Page title="Where are you today?">
      <div className="stack stack-l">
        <Slider label={areaQuestions[area]} minLabel="Not at all" maxLabel="As much as it could" value={value} onChange={setValue} />
        {missing && value === null ? <FieldError>Move the slider, or skip this one.</FieldError> : null}
        <div className="row">
          <Button onClick={() => (value === null ? setMissing(true) : onDone(value))}>Continue</Button>
          <Button variant="quiet" onClick={() => onDone(null)}>
            Skip this
          </Button>
        </div>
      </div>
    </Page>
  )
}

function Choice({ detail, onPick }: { detail: ProgrammeSessionDetail; onPick: (activityId: string) => void }) {
  const [chosen, setChosen] = useState<string | null>(null)
  const [missing, setMissing] = useState(false)
  return (
    <Page title={detail.title}>
      <ChoiceList
        legend="What feels right today?"
        error={missing && chosen === null ? 'Choose one to go on.' : null}
        options={detail.choices.map(({ id, name, minutes, summary }) => ({ value: id, label: `${name}, ${minutesText(minutes)}`, hint: summary }))}
        value={chosen}
        onChange={setChosen}
      />
      <div className="row">
        <Button onClick={() => (chosen === null ? setMissing(true) : onPick(chosen))}>Continue</Button>
        <LinkButton variant="quiet" to={back.to}>
          {back.label}
        </LinkButton>
      </div>
    </Page>
  )
}

/** The parts one after another. Questionnaires come last, on their own screens (D-52). */
function Parts({ detail, picked }: { detail: ProgrammeSessionDetail; picked: string | null }) {
  const parts = detail.parts.filter((part) => part.type !== 'questions')
  const withQuestions = parts.length < detail.parts.length
  const [index, setIndex] = useState(0)
  const [seconds, setSeconds] = useState(0)
  const [areaRating, setAreaRating] = useState<number | null>(null)
  const part = parts[index]
  const last = index === parts.length - 1
  // What someone wrote is still on the screen then, so they decide when to go on.
  const stays = last || (part?.type === 'activity' && part.activity.kind === 'journal')

  const onFinished = useCallback(
    ({ durationSeconds }: Finished) => {
      setSeconds((before) => before + durationSeconds)
      if (!stays) setIndex(index + 1)
    },
    [index, stays],
  )
  const onStopped = useCallback(() => undefined, [])
  const finish = (
    <Finish
      sessionId={detail.id}
      withQuestions={withQuestions}
      completion={{ durationSeconds: Math.min(seconds, longest), ...(picked ? { activityId: picked } : {}), ...(areaRating === null ? {} : { areaRating }) }}
    />
  )
  const place = useQuery(queries.programmes()).data
  const found = placeOf(place, detail.id)
  const line = (
    <p className="session-place">
      {found ? `Week ${found.week.number}: ` : ''}
      {detail.title}
      {parts.length > 1 && part ? `, part ${index + 1} of ${parts.length}` : ''}
    </p>
  )
  if (!part) return <Page title="All done">{finish}</Page>
  return (
    <>
      {line}
      {part.type === 'area_rating' ? (
        <AreaRating
          key={index}
          area={part.area}
          onDone={(value) => {
            setAreaRating(value)
            setIndex(index + 1)
          }}
        />
      ) : (
        <ActivityPlayer key={index} session={part} onFinished={onFinished} onStopped={onStopped} exit={back}>
          {last ? (
            finish
          ) : (
            <div>
              <Button onClick={() => setIndex(index + 1)}>Go on to the next part</Button>
            </div>
          )}
        </ActivityPlayer>
      )}
    </>
  )
}

function Session({ sessionId }: { sessionId: string }) {
  const [picked, setPicked] = useState<string | null>(null)
  const session = useQuery(queries.programmeSession(sessionId, picked ?? undefined))
  const opened = session.data !== undefined && (session.data.choices.length === 0 || picked !== null)
  useEffect(() => {
    if (opened) recordEvent('session_started', { session_id: sessionId })
  }, [opened, sessionId])
  if (session.data) {
    return opened ? <Parts key={picked ?? 'all'} detail={session.data} picked={picked} /> : <Choice detail={session.data} onPick={setPicked} />
  }
  const locked = hasCode(session.error, 'session_locked')
  const paused = hasCode(session.error, 'programme_paused')
  return (
    <Page title="Session">
      {locked || paused ? (
        <Status>
          <p>{paused ? 'The programme is paused. Carry on with it first, and this session opens again.' : 'This session isn’t open yet. The ones before it come first.'}</p>
        </Status>
      ) : (
        <Loaded query={session}>{() => null}</Loaded>
      )}
      {session.isError ? (
        <div>
          <LinkButton variant={locked || paused ? 'primary' : 'quiet'} to={back.to}>
            {back.label}
          </LinkButton>
        </div>
      ) : null}
    </Page>
  )
}

export function ProgrammeSessionPage() {
  const { sessionId = '' } = useParams()
  return <Session key={sessionId} sessionId={sessionId} />
}
