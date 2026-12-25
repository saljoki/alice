import { useMutation, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { alice } from '../../api/alice.ts'
import type { AddOnArea, LifeArea, Programmes } from '../../api/types.ts'
import { focusHeading } from '../../app/focusHeading.ts'
import { queries } from '../../queries/queries.ts'
import { Button, ChoiceList, problemText, Status } from '../../ui/index.ts'

/**
 * An add-on for one part of life (R11). Only ever an offer: saying no has no consequences.
 * There is one add-on at a time, so starting this one ends one that is paused.
 */
export function AddOnOffer({ areas, paused }: { areas: readonly AddOnArea[]; paused: string | null }) {
  const client = useQueryClient()
  const [chosen, setChosen] = useState<LifeArea | null>(areas.length === 1 ? (areas[0]?.area ?? null) : null)
  const [missing, setMissing] = useState(false)
  const onSuccess = ({ programmes }: { programmes: Programmes }) => {
    client.setQueryData(queries.programmes().queryKey, programmes)
    focusHeading()
  }
  const start = useMutation({ mutationFn: alice.startAddOn, onSuccess })
  const decline = useMutation({ mutationFn: alice.declineAddOns, onSuccess })
  const only = areas.length === 1 ? areas[0] : undefined
  const error = start.error ?? decline.error
  return (
    <section className="card stack" aria-labelledby="offer">
      <h2 id="offer">Something extra, if you’d like it</h2>
      <p>You told us that something is weighing on you. These short sessions may take some of the weight off, alongside everything else you do here.</p>
      {only ? (
        <div>
          <h3>{only.title}</h3>
          <p>{only.description}</p>
        </div>
      ) : (
        <ChoiceList
          legend="Which one fits best?"
          error={missing && chosen === null ? 'Choose one to go on.' : null}
          options={areas.map(({ area, title, description }) => ({ value: area, label: title, hint: description }))}
          value={chosen}
          onChange={setChosen}
        />
      )}
      {paused ? <p>If you start, it takes the place of “{paused}”, which is paused at the moment.</p> : null}
      {error ? <Status tone="error">{problemText(error)}</Status> : null}
      <div className="row">
        <Button busy={start.isPending} onClick={() => (chosen ? start.mutate(chosen) : setMissing(true))}>
          Start these sessions
        </Button>
        <Button variant="secondary" busy={decline.isPending} onClick={() => decline.mutate()}>
          No, thanks
        </Button>
      </div>
    </section>
  )
}
