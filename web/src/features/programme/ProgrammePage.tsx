import { useQuery } from '@tanstack/react-query'
import { Page } from '../../app/Page.tsx'
import type { CurrentPlan, Programmes } from '../../api/types.ts'
import { queries } from '../../queries/queries.ts'
import { LinkButton, Loaded } from '../../ui/index.ts'
import { AddOnOffer } from './AddOnOffer.tsx'
import { Programme, SetAside } from './Programme.tsx'
import './programme.css'

const titleOf = ({ calm, addOn }: Programmes): string => (calm && addOn ? 'Your programmes' : (calm?.title ?? addOn?.title ?? 'Programmes'))

type OverviewProps = { programmes: Programmes; today: string; plan: CurrentPlan['plan'] | undefined }

function Overview({ programmes: { calm, addOn, addOnOffer }, today, plan }: OverviewProps) {
  const both = calm !== null && addOn !== null
  if (!calm && !addOn && !addOnOffer) {
    return (
      <>
        <p>There’s no programme for you at the moment.</p>
        <div>
          <LinkButton to="/">Go to Home</LinkButton>
        </div>
      </>
    )
  }
  return (
    <div className="programmes">
      {calm ? plan === 'calm' ? <Programme programme={calm} kind="calm" today={today} heading={both ? calm.title : undefined} /> : <SetAside programme={calm} onFlexibleWeek={plan === 'flexible'} /> : null}
      {addOn ? <Programme programme={addOn} kind="add-on" today={today} heading={both ? addOn.title : undefined} /> : null}
      {addOnOffer ? <AddOnOffer areas={addOnOffer.areas} paused={addOn?.status === 'paused' ? addOn.title : null} /> : null}
    </div>
  )
}

export function ProgrammePage() {
  const programmes = useQuery(queries.programmes())
  const allocation = useQuery(queries.allocation())
  const me = useQuery(queries.me()).data
  return (
    <Page title={programmes.data ? titleOf(programmes.data) : 'Programme'}>
      <Loaded query={programmes}>
        {(data) => <Overview programmes={data} today={me?.today ?? ''} plan={allocation.data?.current?.plan} />}
      </Loaded>
    </Page>
  )
}
