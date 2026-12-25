import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useCallback, useState } from 'react'
import { useNavigate, useParams } from 'react-router'
import { alice } from '../../api/alice.ts'
import type { ActivitySession, SlotCompletion, Week } from '../../api/types.ts'
import { Page } from '../../app/Page.tsx'
import { queries } from '../../queries/queries.ts'
import { useText } from '../../queries/useText.ts'
import { Button, LinkButton, Loaded, Status, WeekScene } from '../../ui/index.ts'
import { ActivityPlayer, type Finished } from '../player/ActivityPlayer.tsx'
import { Rating } from '../player/Rating.tsx'
import { SoFar, weekCount } from './WeekList.tsx'

const back = { to: '/plan', label: 'Back to this week' }

function PlannedSession({ session }: { session: ActivitySession }) {
  const { slotId } = session
  const client = useQueryClient()
  const navigate = useNavigate()
  const text = useText()
  const [completionId] = useState(() => crypto.randomUUID())
  const { mutate, ...complete } = useMutation({
    mutationFn: (completion: SlotCompletion) => alice.completeSlot(slotId, completion),
    onSuccess: (week: Week) => {
      client.setQueryData(queries.week().queryKey, week)
      void client.invalidateQueries({ queryKey: ['history'] })
    },
  })
  const onFinished = useCallback((finished: Finished) => mutate({ completionId, stoppedEarly: false, ...finished }), [completionId, mutate])
  // Only a note for the backend. Whatever happens to it, the user moves on.
  const onStopped = (durationSeconds: number) =>
    void alice.completeSlot(slotId, { completionId: crypto.randomUUID(), durationSeconds, stoppedEarly: true }).catch(() => undefined)

  // The picture is there while it saves, and its new part then fills with colour.
  const cached = useQuery(queries.week()).data
  const week = cached?.status === 'active' ? cached : null
  const today = useQuery(queries.me()).data?.today
  const slot = week?.slots.find((one) => one.id === slotId)
  return (
    <ActivityPlayer session={session} onFinished={onFinished} onStopped={onStopped} exit={back}>
      {week && today ? (
        <div className="activity-picture">
          <WeekScene slots={week.slots} today={today} />
        </div>
      ) : null}
      {complete.isError ? (
        <Status tone="error">
          <p>This isn’t saved yet. Check your connection, then try again.</p>
          <div>
            <Button variant="secondary" onClick={() => complete.variables && mutate(complete.variables)}>
              Try again
            </Button>
          </div>
        </Status>
      ) : complete.isSuccess ? (
        <>
          <div>
            {week ? <h2>{weekCount(week)}</h2> : null}
            {week ? <SoFar week={week} /> : null}
            <p className="lead">{text(week && week.done === week.total ? 'week.complete' : 'activity.done')}</p>
          </div>
          <Rating slotId={slotId} value={slot?.rating ?? null} />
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
