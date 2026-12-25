import { useQuery } from '@tanstack/react-query'
import { nextSession, weekOf } from '../../domain/programme.ts'
import { queries } from '../../queries/queries.ts'
import { Card, LinkButton } from '../../ui/index.ts'

/** For Home: an add-on that is running or on offer. The Calm Programme has its own place there, instead of the week. */
export function ProgrammeNote() {
  const programmes = useQuery(queries.programmes()).data
  const addOn = programmes?.addOn?.status === 'active' ? programmes.addOn : null
  const next = addOn ? nextSession(addOn) : undefined
  if (addOn && next) {
    return (
      <Card labelledBy="add-on">
        <h2 id="add-on">{addOn.title}</h2>
        <p>
          Week {addOn.currentWeek} of {addOn.weeks.length}: {weekOf(addOn)?.theme}
        </p>
        <div className="row">
          <LinkButton to={`/programme/sessions/${encodeURIComponent(next.id)}`}>Open “{next.title}”</LinkButton>
          <LinkButton variant="quiet" to="/programme">
            See all sessions
          </LinkButton>
        </div>
      </Card>
    )
  }
  if (!programmes?.addOnOffer) return null
  return (
    <Card labelledBy="add-on">
      <h2 id="add-on">Something extra, if you’d like it</h2>
      <p>A few short sessions for something that’s weighing on you.</p>
      <div>
        <LinkButton variant="secondary" to="/programme">
          Have a look
        </LinkButton>
      </div>
    </Card>
  )
}
