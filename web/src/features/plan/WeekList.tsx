import { useMutation, useQueryClient } from '@tanstack/react-query'
import { type ReactNode, useEffect, useRef, useState } from 'react'
import { Link } from 'react-router'
import { alice } from '../../api/alice.ts'
import type { ActiveWeek, Slot } from '../../api/types.ts'
import { minutesText } from '../../domain/guide.ts'
import { pillarNames } from '../../domain/pillars.ts'
import { queries } from '../../queries/queries.ts'
import { useText } from '../../queries/useText.ts'
import { Button, Dialog, DoneIcon, LinkButton, PillarIcon, problemText, Status } from '../../ui/index.ts'
import { Rating } from '../player/Rating.tsx'
import './plan.css'

/** With {@link SoFar} the only counts in the app: no streaks, no percentages (D-57). */
export const weekCount = (week: ActiveWeek) => `${week.done} of ${week.total} this week`

/** Never goes back to zero, whatever happens in a week (D-57). */
export const SoFar = ({ week: { doneEver } }: { week: ActiveWeek }) =>
  doneEver === 0 ? null : <p className="soft">{doneEver === 1 ? '1 activity' : `${doneEver} activities`} since you started</p>

const about = ({ activity }: Slot) => `${activity.pillars.map((pillar) => pillarNames[pillar]).join(' and ')}, ${minutesText(activity.minutes)}`

/** Takes the focus, because the button that was pressed is gone. */
function Told({ children }: { children: ReactNode }) {
  const ref = useRef<HTMLDivElement>(null)
  useEffect(() => ref.current?.focus(), [])
  return (
    <div ref={ref} tabIndex={-1}>
      <Status>{children}</Status>
    </div>
  )
}

const focusFirstChoice = (rating: HTMLDivElement | null) => rating?.querySelector('input')?.focus()

function SkipDialog({ slot, onClose, onSkipped }: { slot: Slot; onClose: () => void; onSkipped: () => void }) {
  const client = useQueryClient()
  const skip = useMutation({
    mutationFn: () => alice.skipSlot(slot.id),
    onSuccess: (week) => {
      client.setQueryData(queries.week().queryKey, week)
      onSkipped()
    },
    onError: () => void client.invalidateQueries({ queryKey: queries.week().queryKey }),
  })
  return (
    <Dialog
      title={`Skip ${slot.activity.name}?`}
      onClose={onClose}
      actions={
        <>
          <Button onClick={onClose}>Keep it</Button>
          <Button variant="secondary" busy={skip.isPending} onClick={() => skip.mutate()}>
            Skip it
          </Button>
          <LinkButton variant="quiet" to={`/plan/${slot.id}/swap`}>
            Swap it instead
          </LinkButton>
        </>
      }
    >
      <p>It comes off your list for this week. The other activities stay as they are.</p>
      {skip.isError ? (
        <Status tone="error">
          <p>{problemText(skip.error)}</p>
        </Status>
      ) : null}
    </Dialog>
  )
}

function SlotRow({ slot, detailed, onSkip }: { slot: Slot; detailed: boolean; onSkip: () => void }) {
  const { activity, status } = slot
  const planned = status === 'planned'
  const [rating, setRating] = useState(false)
  return (
    <li className={`slot slot-${status}`}>
      <PillarIcon pillar={activity.pillars[0] ?? 'calm'} size={44} />
      <div className="slot-text">
        {detailed ? <h3>{activity.name}</h3> : <Link to={`/plan/${slot.id}/session`}>{activity.name}</Link>}
        <p className="small soft">{about(slot)}</p>
        {detailed ? <p>{activity.summary}</p> : null}
        {detailed && status === 'done' && slot.rating !== null ? <p className="small soft">Rated {slot.rating} of 5</p> : null}
        {detailed && planned ? (
          <div className="slot-actions">
            <LinkButton to={`/plan/${slot.id}/session`}>
              Open<span className="visually-hidden"> {activity.name}</span>
            </LinkButton>
            <LinkButton variant="quiet" to={`/plan/${slot.id}/swap`}>
              Swap<span className="visually-hidden"> {activity.name}</span>
            </LinkButton>
            <Button variant="quiet" onClick={onSkip}>
              Skip<span className="visually-hidden"> {activity.name}</span>
            </Button>
          </div>
        ) : null}
        {detailed && status === 'done' ? (
          <>
            <div className="slot-actions">
              {slot.rating === null && !rating ? (
                <Button variant="quiet" onClick={() => setRating(true)}>
                  Say how it was<span className="visually-hidden">: {activity.name}</span>
                </Button>
              ) : null}
              <LinkButton variant="quiet" to={`/plan/${slot.id}/session`}>
                Do it again<span className="visually-hidden">: {activity.name}</span>
              </LinkButton>
            </div>
            {rating ? (
              <div ref={focusFirstChoice}>
                <Rating slotId={slot.id} value={slot.rating} />
              </div>
            ) : null}
          </>
        ) : null}
        {detailed && status === 'skipped' ? (
          <div className="slot-actions">
            <LinkButton variant="quiet" to={`/plan/${slot.id}/session`}>
              Do it after all<span className="visually-hidden">: {activity.name}</span>
            </LinkButton>
          </div>
        ) : null}
      </div>
      {status === 'done' ? (
        <span className="slot-state slot-state-done">
          <DoneIcon size={20} /> Done
        </span>
      ) : status === 'skipped' ? (
        <span className="slot-state">Skipped</span>
      ) : null}
    </li>
  )
}

/** This week's activities. `detailed` adds what each one is, and starting, swapping and skipping. */
export function WeekList({ week, detailed = false }: { week: ActiveWeek; detailed?: boolean }) {
  const text = useText()
  const [skipping, setSkipping] = useState<Slot | null>(null)
  const [skipped, setSkipped] = useState<string | null>(null)
  return (
    <>
      {skipped ? (
        <Told key={skipped}>
          <p>{text('activity.skipped')}</p>
        </Told>
      ) : null}
      <ul className={`slots${detailed ? ' slots-detailed' : ''}`}>
        {week.slots.map((slot) => (
          <SlotRow key={slot.id} slot={slot} detailed={detailed} onSkip={() => setSkipping(slot)} />
        ))}
      </ul>
      {skipping ? (
        <SkipDialog
          slot={skipping}
          onClose={() => setSkipping(null)}
          onSkipped={() => {
            setSkipping(null)
            setSkipped(skipping.id)
          }}
        />
      ) : null}
    </>
  )
}
