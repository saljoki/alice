import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useCallback, useEffect, useState } from 'react'
import { useNavigate, useParams } from 'react-router'
import { alice } from '../../api/alice.ts'
import type { ActivitySession, SlotCompletion, Week } from '../../api/types.ts'
import { focusHeading } from '../../app/focusHeading.ts'
import { Page } from '../../app/Page.tsx'
import { forgetFinished, noteFinished } from '../../domain/finishedLog.ts'
import { queries, saveWaitingActivities, useOwner } from '../../queries/queries.ts'
import { useText } from '../../queries/useText.ts'
import { Button, LinkButton, Loaded, Status, WeekScene } from '../../ui/index.ts'
import { ActivityPlayer, type Finished } from '../player/ActivityPlayer.tsx'
import { Rating } from '../player/Rating.tsx'
import { SoFar, weekCount } from './WeekList.tsx'

const back = { to: '/plan', label: 'Back to this week' }

function PlannedSession({ session }: { session: ActivitySession }) {
  const { slotId } = session
  const activityId = session.activity.id
  const client = useQueryClient()
  const navigate = useNavigate()
  const text = useText()
  // Whoever opened it. They can be signed out by the time it is finished, in another tab.
  const [owner] = useState(useOwner())
  const [completionId] = useState(() => crypto.randomUUID())
  const { mutate, ...complete } = useMutation({
    mutationFn: (completion: SlotCompletion) => alice.completeSlot(slotId, completion),
    onMutate: () => client.getQueryData(queries.week().queryKey),
    onSuccess: (week: Week) => {
      forgetFinished(completionId)
      client.setQueryData(queries.week().queryKey, week)
      void client.invalidateQueries({ queryKey: ['history'] })
    },
  })
  const onFinished = useCallback(
    (finished: Finished) => {
      const completion = { completionId, activityId, stoppedEarly: false, finishedAt: new Date().toISOString(), ...finished }
      noteFinished(slotId, completion, owner)
      mutate(completion)
    },
    [activityId, completionId, mutate, owner, slotId],
  )
  // Leaving after a failed save is another chance.
  useEffect(() => () => void saveWaitingActivities(client), [client])
  // Only a note for the backend. Whatever happens to it, the user moves on.
  const onStopped = (durationSeconds: number) =>
    void alice.completeSlot(slotId, { completionId: crypto.randomUUID(), activityId, durationSeconds, stoppedEarly: true }).catch(() => undefined)

  // The picture is there while it saves, and its new part then fills with colour.
  const cached = useQuery(queries.week()).data
  const week = cached?.status === 'active' ? cached : null
  const today = useQuery(queries.me()).data?.today
  // Swapped in another window meanwhile: it can count in another place, or only in the history when the new one is done.
  const slot = week?.slots.find((one) => one.activity.id === activityId && one.status === 'done')
  const onlyInHistory = !slot && week?.slots.some((one) => one.id === slotId)
  // An activity of last week, or one that is done again, doesn't add to this week.
  const before = complete.context
  const adds = week && before?.status === 'active' && before.weekStart === week.weekStart && week.done > before.done
  return (
    <ActivityPlayer session={session} onFinished={onFinished} onStopped={onStopped} exit={back}>
      {week && today ? (
        <div className="activity-picture">
          <WeekScene slots={week.slots} today={today} />
        </div>
      ) : null}
      {complete.isError ? (
        <Status tone="error">
          <p>This isn’t saved yet. Check your connection, then try again. If you leave now, Alice saves it on your next visit from this device.</p>
          <div>
            <Button
              variant="secondary"
              onClick={() => {
                if (complete.variables) mutate(complete.variables)
                focusHeading()
              }}
            >
              Try again
            </Button>
          </div>
        </Status>
      ) : complete.isSuccess ? (
        <>
          <div>
            {week ? <h2>{weekCount(week)}</h2> : null}
            {week ? <SoFar week={week} /> : null}
            <p className="lead">{week && week.done === week.total ? text('week.complete') : adds ? text('activity.done') : 'Nicely done.'}</p>
          </div>
          {onlyInHistory ? null : <Rating slotId={slot?.id ?? slotId} value={slot?.rating ?? null} />}
          <div className="row">
            <Button onClick={() => void navigate(back.to)}>{back.label}</Button>
          </div>
        </>
      ) : (
        <p role="status">Saving</p>
      )}
    </ActivityPlayer>
  )
}

export function SessionPage() {
  const { slotId = '' } = useParams()
  const session = useQuery(queries.activitySession(slotId))
  if (session.data) return <PlannedSession key={session.data.slotId} session={session.data} />
  return (
    <Page title="Activity">
      <Loaded query={session}>{() => null}</Loaded>
      {session.isError ? (
        <div>
          <LinkButton variant="quiet" to={back.to}>
            {back.label}
          </LinkButton>
        </div>
      ) : null}
    </Page>
  )
}
