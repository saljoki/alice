import { useQuery } from '@tanstack/react-query'
import { OverlayLink } from '../../app/controls.tsx'
import { Page } from '../../app/Page.tsx'
import type { ActiveWeek } from '../../api/types.ts'
import { longDay } from '../../domain/dates.ts'
import { helpContent } from '../../domain/help.ts'
import { queries } from '../../queries/queries.ts'
import { useText } from '../../queries/useText.ts'
import { Card, LinkButton, Loaded, WeekScene } from '../../ui/index.ts'
import { NoWeek } from '../plan/NoWeek.tsx'
import { SoFar, weekCount, WeekList } from '../plan/WeekList.tsx'
import { ProgrammeNote } from '../programme/ProgrammeNote.tsx'
import { CheckinCard } from './CheckinCard.tsx'
import { TrendCard } from './TrendCard.tsx'
import './home.css'

/** Shown while S2 still holds, after S3, and when the backend can't say (D-37, D-38). The words are the ones of the help screen. */
function HelpCard() {
  const card = useQuery(queries.safetyCard())
  if (!(card.data?.show ?? card.isError)) return null
  return (
    <Card tone="help" labelledBy="help-card">
      <h2 id="help-card">Talk to someone</h2>
      <p>{helpContent.message}</p>
      <div>
        <OverlayLink to="/help" className="button button-primary">
          See who you can talk to
        </OverlayLink>
      </div>
    </Card>
  )
}

/** Questions that are due again and a new suggestion for the plan (D-52, D-53). Neither blocks the day. */
function Tasks() {
  const text = useText()
  const due = useQuery(queries.due()).data
  const offer = useQuery(queries.allocation()).data?.offer
  const left = due ? due.itemsTotal - due.itemsAnswered : 0
  return (
    <>
      {due?.occasion && due.next ? (
        <Card labelledBy="due">
          <h2 id="due">A few questions, when you have time</h2>
          <p>{text('reassessment.intro')}</p>
          <div className="row">
            <LinkButton to="/questionnaires">{due.itemsAnswered > 0 ? 'Carry on' : 'Answer them'}</LinkButton>
            <span className="soft">{left === 1 ? '1 question' : `${left} questions`}</span>
          </div>
        </Card>
      ) : null}
      {offer ? (
        <Card labelledBy="offer">
          <h2 id="offer">A new suggestion for your plan</h2>
          <p>It’s based on your latest answers. You can take it, change it or keep what you have.</p>
          <div>
            <LinkButton to="/your-plan">Have a look</LinkButton>
          </div>
        </Card>
      ) : null}
    </>
  )
}

function WeekCard({ week, today }: { week: ActiveWeek; today: string }) {
  const text = useText()
  return (
    <section className="week" aria-labelledby="week">
      <div className="week-picture">
        <WeekScene slots={week.slots} today={today} />
      </div>
      <div className="week-text stack">
        <div>
          <h2 id="week">{weekCount(week)}</h2>
          <SoFar week={week} />
        </div>
        {week.done === week.total ? <p>{text('week.complete')}</p> : null}
        <WeekList week={week} />
        <div>
          <LinkButton variant="secondary" to="/plan">
            {week.slots.some((slot) => slot.status === 'planned') ? 'Swap or skip an activity' : 'See your week'}
          </LinkButton>
        </div>
      </div>
    </section>
  )
}

export function HomePage() {
  const text = useText()
  const me = useQuery(queries.me()).data
  const week = useQuery(queries.week())
  // Loaded ahead, so that SOS suggests the right exercise at once and with no network.
  useQuery(queries.sos())
  return (
    <Page title={me ? longDay(me.today) : 'Today'}>
      <p className="lead home-greeting">{text('home.greeting')}</p>
      <div className="home">
        <div className="home-part">
          <HelpCard />
          <CheckinCard />
        </div>
        <div className="home-part home-week">
          <Tasks />
          <Loaded query={week}>
            {(data) => (data.status === 'active' ? <WeekCard week={data} today={me?.today ?? data.weekStart} /> : <NoWeek />)}
          </Loaded>
          <ProgrammeNote />
        </div>
        <div className="home-part">
          <TrendCard />
        </div>
      </div>
    </Page>
  )
}
