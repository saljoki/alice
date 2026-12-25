import { useMutation, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { alice } from '../../api/alice.ts'
import { queries } from '../../queries/queries.ts'
import { ChoiceList, Status } from '../../ui/index.ts'

const options = [1, 2, 3, 4, 5].map((value) => ({ value, label: String(value) }))

/** Saves itself with one touch and can be changed. */
export function Rating({ slotId, value }: { slotId: string; value: number | null }) {
  const client = useQueryClient()
  const [chosen, setChosen] = useState<number | null>(null)
  const rate = useMutation({
    // One after the other, so that the last choice is the one that stays.
    scope: { id: `rating ${slotId}` },
    mutationFn: (rating: number) => alice.rateSlot(slotId, rating),
    onSuccess: (week) => {
      client.setQueryData(queries.week().queryKey, week)
      void client.invalidateQueries({ queryKey: ['history'] })
    },
    onError: (_, rating) => setChosen((now) => (now === rating ? null : now)),
  })
  return (
    <div className="stack rating">
      <ChoiceList
        legend="How was it for you?"
        hint="1 is not for me, 5 is just right. It helps Alice choose your next activities."
        layout="row"
        options={options}
        value={chosen ?? value}
        onChange={(rating) => {
          setChosen(rating)
          rate.mutate(rating)
        }}
      />
      {rate.isError ? (
        <Status tone="error">
          <p>That wasn’t saved. Choose a number to try again.</p>
        </Status>
      ) : rate.isSuccess ? (
        <Status tone="success">
          <p>Thanks, that’s saved.</p>
        </Status>
      ) : null}
    </div>
  )
}
