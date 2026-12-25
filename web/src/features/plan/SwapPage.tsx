import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useNavigate, useParams } from 'react-router'
import { alice } from '../../api/alice.ts'
import type { ActivitySummary } from '../../api/types.ts'
import { moveOn } from '../../app/controls.tsx'
import { Page } from '../../app/Page.tsx'
import { minutesText } from '../../domain/guide.ts'
import { pillarNames } from '../../domain/pillars.ts'
import { queries } from '../../queries/queries.ts'
import { Button, LinkButton, Loaded, PillarIcon, problemText, Status } from '../../ui/index.ts'
import type { PlanState } from './PlanPage.tsx'
import './plan.css'

export function SwapPage() {
  const { slotId = '' } = useParams()
  const client = useQueryClient()
  const navigate = useNavigate()
  const alternatives = useQuery(queries.alternatives(slotId))
  const week = useQuery(queries.week()).data
  const current = week?.status === 'active' ? week.slots.find((slot) => slot.id === slotId)?.activity : undefined
  const swap = useMutation({
    mutationFn: (activity: ActivitySummary) => alice.swapActivity(slotId, activity.id),
    onSuccess: (changed, activity) => {
      client.setQueryData(queries.week().queryKey, changed)
      const state: PlanState = { message: `${activity.name} is now part of your week.` }
      void moveOn(() => navigate('/plan', { replace: true, state }))
    },
    onError: () => void client.invalidateQueries({ queryKey: queries.week().queryKey }),
  })
  return (
    <Page title="Swap an activity">
      <div className="reading stack">
        {current ? <p className="lead">What would you like to do instead of {current.name}?</p> : null}
        {swap.isError ? (
          <Status tone="error">
            <p>{problemText(swap.error)}</p>
          </Status>
        ) : null}
        <Loaded query={alternatives}>
          {(data) =>
            data.alternatives.length === 0 ? (
              <p>There’s nothing to swap this with right now.</p>
            ) : (
              <ul className="card slots">
                {data.alternatives.map((activity) => (
                  <li key={activity.id} className="slot">
                    <PillarIcon pillar={activity.pillars[0] ?? 'calm'} size={44} />
                    <div className="slot-text">
                      <h2 className="slot-name">{activity.name}</h2>
                      <p className="small soft">
                        {activity.pillars.map((pillar) => pillarNames[pillar]).join(' and ')}, {minutesText(activity.minutes)}
                      </p>
                      <p>{activity.summary}</p>
                    </div>
                    <div className="slot-choose">
                      <Button variant="secondary" busy={swap.isPending} onClick={() => swap.mutate(activity)}>
                        Choose<span className="visually-hidden"> {activity.name}</span>
                      </Button>
                    </div>
                  </li>
                ))}
              </ul>
            )
          }
        </Loaded>
        <div className="swap-back">
          <LinkButton variant="quiet" to="/plan">
            Keep things as they are
          </LinkButton>
        </div>
      </div>
    </Page>
  )
}
