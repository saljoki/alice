import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { alice } from '../../api/alice.ts'
import type { Programmes, ProgrammeSessionCompletion } from '../../api/types.ts'
import { focusHeading } from '../../app/focusHeading.ts'
import { placeOf } from '../../domain/programme.ts'
import { queries } from '../../queries/queries.ts'
import { Button, ChoiceList, LinkButton, problemText, Status } from '../../ui/index.ts'
import { useUnsent } from './useUnsent.ts'

const ratings = [1, 2, 3, 4, 5].map((value) => ({ value, label: String(value) }))

type Props = { sessionId: string; completion: Omit<ProgrammeSessionCompletion, 'completionId' | 'rating'>; withQuestions: boolean }

/** The last screen of a session. The rating goes along with the completion, so it is asked before saving. */
export function Finish({ sessionId, completion, withQuestions }: Props) {
  const client = useQueryClient()
  const [completionId] = useState(() => crypto.randomUUID())
  const [rating, setRating] = useState<number | null>(null)
  const due = useQuery({ ...queries.due(), enabled: withQuestions }).data
  // Every session stays open after the end, so a finished programme isn't always one that has just ended.
  const [repeated] = useState(() => placeOf(client.getQueryData(queries.programmes().queryKey), sessionId)?.programme.status === 'finished')
  const complete = (stars: number | null) => alice.completeProgrammeSession(sessionId, { completionId, ...completion, ...(stars === null ? {} : { rating: stars }) })
  const keep = ({ programmes }: { programmes: Programmes }) => {
    client.setQueryData(queries.programmes().queryKey, programmes)
    // It counts in both.
    void client.invalidateQueries({ queryKey: queries.week().queryKey })
    void client.invalidateQueries({ queryKey: ['history'] })
  }
  const save = useMutation({
    mutationFn: complete,
    onSuccess: (saved) => {
      keep(saved)
      focusHeading()
    },
  })
  useUnsent(save.isIdle || save.isError, () => void complete(save.variables ?? null).then(keep).catch(() => undefined))

  if (!save.isSuccess) {
    return (
      <div className="stack stack-l">
        <ChoiceList
          legend="How was it for you?"
          hint="1 is not for me, 5 is just right. You can leave this out."
          layout="row"
          options={ratings}
          value={rating}
          onChange={setRating}
        />
        {save.isError ? (
          <Status tone="error">
            <p>This isn’t saved yet. {problemText(save.error)}</p>
          </Status>
        ) : null}
        <div>
          <Button busy={save.isPending} onClick={() => save.mutate(rating)}>
            {save.isPending ? 'Saving' : 'Finish'}
          </Button>
        </div>
      </div>
    )
  }

  const { programmes } = save.data
  const programme = placeOf(programmes, sessionId)?.programme
  const questions = withQuestions && due?.next ? due.itemsTotal - due.itemsAnswered : 0
  const ended = !repeated && programme?.status === 'finished'
  return (
    <div className="stack stack-l">
      <Status tone="success">
        <p>{ended ? `Saved. That was the last session of ${programme.programmeId === 'calm' ? 'the programme' : `“${programme.title}”`}.` : 'Saved. That’s one more session done.'}</p>
      </Status>
      {questions > 0 ? (
        <section className="card stack" aria-labelledby="questions">
          <h2 id="questions">A few questions to go with it</h2>
          <p>
            Some weeks have gone by, so Alice asks {questions === 1 ? 'one question' : `${questions} questions`} again to check that your plan still suits you. You can stop halfway and carry on within a day.
          </p>
          <div className="row">
            <LinkButton to="/questionnaires">Answer them now</LinkButton>
            <LinkButton variant="secondary" to="/programme">
              Later
            </LinkButton>
          </div>
          <p className="small soft">If you choose later, you’ll find them on Home.</p>
        </section>
      ) : ended && programmes.addOnOffer ? (
        <section className="card stack" aria-labelledby="more">
          <h2 id="more">Still on your mind?</h2>
          <p>Some worries take longer, and that’s all right. You can do these sessions again, or try another set.</p>
          <div className="row">
            <LinkButton to="/programme">See what you could do</LinkButton>
            <LinkButton variant="secondary" to="/">
              Not now
            </LinkButton>
          </div>
        </section>
      ) : (
        <div>
          <LinkButton to="/programme">Back to the programme</LinkButton>
        </div>
      )}
    </div>
  )
}
