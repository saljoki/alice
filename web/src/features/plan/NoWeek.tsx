import { useQuery } from '@tanstack/react-query'
import { queries } from '../../queries/queries.ts'
import { Card, LinkButton, Loaded } from '../../ui/index.ts'

function ProgrammeCard() {
  const programmes = useQuery(queries.programmes())
  return (
    <Card labelledBy="programme">
      <h2 id="programme">Your programme</h2>
      <Loaded query={programmes}>
        {({ calm }) => {
          const week = calm?.weeks.find((one) => one.number === calm.currentWeek)
          const next = calm?.status === 'active' ? week?.sessions.find((one) => one.state === 'open') : undefined
          return (
            <>
              {calm && week ? (
                <p>
                  Week {week.number} of {calm.weeks.length}: {week.theme}
                  {calm.status === 'paused' ? '. Paused for now.' : ''}
                </p>
              ) : null}
              <div className="row">
                {next ? <LinkButton to={`/programme/sessions/${encodeURIComponent(next.id)}`}>Open {next.title}</LinkButton> : null}
                <LinkButton variant={next ? 'quiet' : 'primary'} to="/programme">
                  See the whole programme
                </LinkButton>
              </div>
            </>
          )
        }}
      </Loaded>
    </Card>
  )
}

/** In place of the week: someone on a programme, or someone who chose to go without a plan (D-54). */
export function NoWeek() {
  const plan = useQuery(queries.allocation()).data?.current?.plan
  if (plan === 'calm') return <ProgrammeCard />
  return (
    <Card labelledBy="no-plan">
      <h2 id="no-plan">No plan for now</h2>
      <p>You have the daily check-in and SOS. If you’d like a few activities for each week as well, you can choose a plan whenever it suits you.</p>
      <div>
        <LinkButton to="/settings/plan">Choose a plan</LinkButton>
      </div>
    </Card>
  )
}
