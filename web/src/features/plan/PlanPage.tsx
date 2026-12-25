import { useQuery } from '@tanstack/react-query'
import { useLocation } from 'react-router'
import { Page } from '../../app/Page.tsx'
import type { ActiveWeek } from '../../api/types.ts'
import { addDays, longDay, shortDay } from '../../domain/dates.ts'
import { queries } from '../../queries/queries.ts'
import { useText } from '../../queries/useText.ts'
import { Loaded, Status, WeekScene } from '../../ui/index.ts'
import { NoWeek } from './NoWeek.tsx'
import { SoFar, weekCount, WeekList } from './WeekList.tsx'

/** Handed over by a screen that changed the week. */
export type PlanState = { message: string } | null

function WholeWeek({ week }: { week: ActiveWeek }) {
  const text = useText()
  const me = useQuery(queries.me()).data
  const message = (useLocation().state as PlanState)?.message
  return (
    <div className="stack">
      {message ? (
        <Status tone="success">
          <p>{message}</p>
        </Status>
      ) : null}
      <section className="week" aria-labelledby="count">
        <div className="week-picture">
          <WeekScene slots={week.slots} today={me?.today ?? week.weekStart} />
        </div>
        <div className="week-text stack">
          <div>
            <h2 id="count">{weekCount(week)}</h2>
            <p className="soft">
              {shortDay(week.weekStart)} to {shortDay(week.weekEnd)}
            </p>
            <SoFar week={week} />
          </div>
          {week.done === week.total ? <p>{text('week.complete')}</p> : null}
          <WeekList week={week} detailed />
        </div>
      </section>
      {/* The first plan can run for longer than a week (D-46). */}
      <p className="small soft">
        Your next week starts on {longDay(addDays(week.weekEnd, 1))}, with new activities. Anything you didn’t get to doesn’t carry over.
      </p>
    </div>
  )
}

export function PlanPage() {
  const week = useQuery(queries.week())
  return (
    <Page title="Your week">
      <div className="reading">
        <Loaded query={week}>{(data) => (data.status === 'active' ? <WholeWeek week={data} /> : <NoWeek />)}</Loaded>
      </div>
    </Page>
  )
}
