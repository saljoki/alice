import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { type ReactNode, useEffect, useRef, useState } from 'react'
import { useNavigate } from 'react-router'
import { alice } from '../../api/alice.ts'
import { ApiProblem, hasCode } from '../../api/client.ts'
import type { CurrentPlan, Offer, Pillar } from '../../api/types.ts'
import { Page } from '../../app/Page.tsx'
import { areasOf, focusChoices, type FocusId, focusIdOf } from '../../domain/focusAreas.ts'
import { queries } from '../../queries/queries.ts'
import { Button, ChoiceList, LinkButton, Loaded, PillarLabel, problemText, Status } from '../../ui/index.ts'
import { ChangedYourMind } from '../settings/ChangedYourMind.tsx'
import './offer.css'

const areaHints: Record<FocusId, string> = {
  move: 'More movement in your week, such as walks.',
  connect: 'Feeling closer to other people.',
  'move+connect': 'A bit of each.',
  calm: 'Room to breathe and unwind.',
}

const Areas = ({ areas }: { areas: readonly Pillar[] }) => (
  <span className="areas">
    {areas.map((area) => (
      <PillarLabel key={area} pillar={area} />
    ))}
  </span>
)

const Fact = ({ name, children }: { name: string; children: ReactNode }) => (
  <div className="offer-fact">
    <dt>{name}</dt>
    <dd>{children}</dd>
  </div>
)

const time = (sessions: number, minutes: number) =>
  `${sessions === 1 ? '1 activity' : `${sessions} activities`} a week, up to ${minutes} minutes each`

function FocusChooser({ start, onKeep, onCancel }: { start: readonly Pillar[]; onKeep: (areas: Pillar[]) => void; onCancel: () => void }) {
  const [chosen, setChosen] = useState<FocusId | null>(focusIdOf(start))
  const container = useRef<HTMLDivElement>(null)
  useEffect(() => {
    const choices = container.current
    const first = choices?.querySelector<HTMLElement>('input:checked') ?? choices?.querySelector('input')
    first?.focus()
  }, [])
  return (
    <div ref={container} className="form-stack">
      <ChoiceList
        legend="What would you like to focus on?"
        hint="Every plan has some calm in it, whatever you choose."
        options={focusChoices.map(({ id, areas }) => ({ value: id, label: <Areas areas={areas} />, hint: areaHints[id] }))}
        value={chosen}
        onChange={setChosen}
      />
      <div className="row">
        <Button onClick={() => (chosen ? onKeep(areasOf(chosen)) : onCancel())}>Use this focus</Button>
        <Button variant="quiet" onClick={onCancel}>
          Cancel
        </Button>
      </div>
    </div>
  )
}

type Decision = { decline: true } | { decline: false; plan?: Offer['plan'] }

/** After a reassessment, for someone who has a plan. Without one, any offer is a first plan to them (D-54). */
const changesPlan = (offer: Offer, current: CurrentPlan | null): current is CurrentPlan =>
  offer.reason === 'reassessment' && current !== null && current.plan !== 'core_only'

function OfferDetails({ offer, current }: { offer: Offer; current: CurrentPlan | null }) {
  const client = useQueryClient()
  const navigate = useNavigate()
  const [areas, setAreas] = useState<readonly Pillar[]>(offer.focusAreas)
  const [choosing, setChoosing] = useState(false)
  const plan = useRef<HTMLHeadingElement>(null)
  const hasChosen = useRef(false)
  // Back from choosing the focus, whose buttons are gone.
  useEffect(() => {
    if (hasChosen.current && !choosing) plan.current?.focus()
    hasChosen.current = choosing
  }, [choosing])
  const changed = focusIdOf(areas) !== focusIdOf(offer.focusAreas)
  const again = changesPlan(offer, current)
  const calm = offer.plan === 'calm'
  // Someone who feels better halfway through the programme shouldn't be told to leave it, so staying comes first.
  const leavesCalm = again && current.plan === 'calm' && !calm
  const programme = useQuery({ ...queries.programmes(), enabled: leavesCalm }).data?.calm
  const halfway = leavesCalm && programme?.status !== 'finished'

  const decide = useMutation({
    mutationFn: (decision: Decision) =>
      decision.decline
        ? alice.declineOffer(offer.id)
        : alice.acceptOffer(offer.id, { ...(changed ? { focusAreas: [...areas] } : {}), ...(decision.plan ? { plan: decision.plan } : {}) }),
    onSuccess: async (answer) => {
      client.setQueryData(queries.allocation().queryKey, { offer: null, current: answer.current })
      for (const query of [queries.allocation(), queries.week(), queries.programmes()]) {
        void client.invalidateQueries({ queryKey: query.queryKey })
      }
      await navigate('/')
    },
    onError: (error) => {
      // Answered in another window, or replaced by a newer one.
      if (hasCode(error, 'not_found') || (error instanceof ApiProblem && error.status === 409)) {
        void client.invalidateQueries({ queryKey: queries.allocation().queryKey })
      }
    },
  })

  if (choosing) {
    return (
      <FocusChooser
        start={areas}
        onKeep={(chosen) => {
          setAreas(chosen)
          setChoosing(false)
        }}
        onCancel={() => setChoosing(false)}
      />
    )
  }
  const busy = decide.isPending
  return (
    <>
      {offer.style.length > 0 ? (
        <section className="stack stack-s" aria-labelledby="style">
          <h2 id="style" className="offer-title">
            Your style
          </h2>
          {offer.style.map((line) => (
            <p key={line} className="lead">
              {line}
            </p>
          ))}
        </section>
      ) : null}

      <section className="card stack" aria-labelledby="plan">
        <h2 id="plan" ref={plan} tabIndex={-1}>{calm ? 'The Calm Programme' : again ? 'The new plan' : 'A plan to start with'}</h2>
        <dl className="offer-facts">
          {calm ? null : (
            <Fact name="Focus">
              <Areas areas={areas} />
            </Fact>
          )}
          <Fact name="Time">{time(offer.sessionsPerWeek, offer.minutesPerDay)}</Fact>
          {offer.calm ? (
            <Fact name="Pace">{offer.calm.pace === 'gentler' ? 'Gentler, with fewer sessions a week' : 'Eight weeks, one step after another'}</Fact>
          ) : null}
          {again ? (
            <Fact name="Until now">
              {current.plan === 'calm' ? 'The Calm Programme' : <Areas areas={current.focusAreas} />}
            </Fact>
          ) : null}
        </dl>
        {changed ? <p className="soft">You chose this focus yourself.</p> : null}
        {offer.why.length > 0 && !changed ? (
          <div className="stack stack-s">
            <h3 className="offer-why">Why this plan</h3>
            {offer.why.map((line) => (
              <p key={line}>{line}</p>
            ))}
          </div>
        ) : null}
        {calm ? null : (
          <div className="offer-change">
            <Button variant="quiet" onClick={() => setChoosing(true)}>
              Change the focus
            </Button>
          </div>
        )}
      </section>

      {decide.isError ? (
        <Status tone="error">
          {hasCode(decide.error, 'offline') ? problemText(decide.error) : 'We couldn’t save your choice just now. Try again in a moment.'}
        </Status>
      ) : null}

      <div className="stack">
        <div className="offer-actions">
          {halfway ? (
            <Button busy={busy} onClick={() => decide.mutate({ decline: true })}>
              Finish the programme first
            </Button>
          ) : null}
          <Button variant={halfway ? 'secondary' : 'primary'} busy={busy} onClick={() => decide.mutate({ decline: false })}>
            {again ? 'Change to this plan' : 'Start this plan'}
          </Button>
          {calm && !(again && current.plan === 'flexible') ? (
            <Button variant="secondary" busy={busy} onClick={() => decide.mutate({ decline: false, plan: 'flexible' })}>
              Choose a flexible week instead
            </Button>
          ) : null}
          {halfway ? null : (
            <Button variant={calm ? 'quiet' : 'secondary'} busy={busy} onClick={() => decide.mutate({ decline: true })}>
              {again ? 'Keep my plan as it is' : 'Not now'}
            </Button>
          )}
        </div>
        <p className="small soft">
          {again
            ? `${halfway ? 'If you change now, your place in the programme is kept. ' : ''}Whatever you choose, you can change it at any time in Settings.`
            : 'With “Not now” you still have the daily check-in, SOS and help. You can choose a plan later.'}
        </p>
      </div>
    </>
  )
}

export function OfferPage() {
  const allocation = useQuery(queries.allocation())
  const copy = useQuery(queries.copy())
  const { offer, current } = allocation.data ?? { offer: null, current: null }
  const again = offer !== null && changesPlan(offer, current)
  const intro = again
    ? 'Your latest answers suggest a change. It’s only an offer: nothing changes unless you want it to.'
    : (copy.data?.['offer.intro'] ?? 'We put this together from your answers.')
  return (
    <Page title={again ? 'A change to your plan?' : 'Here’s what may suit you'}>
      <Loaded query={allocation}>
        {(data) =>
          data.offer ? (
            <>
              <p>{intro}</p>
              <OfferDetails key={data.offer.id} offer={data.offer} current={data.current} />
              {data.offer.reason === 'first' ? <ChangedYourMind /> : null}
            </>
          ) : (
            <>
              <p className="lead">There’s no new plan to look at. Your plan stays as it is.</p>
              <div>
                <LinkButton to="/">Go to Home</LinkButton>
              </div>
            </>
          )
        }
      </Loaded>
    </Page>
  )
}
