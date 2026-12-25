import { useQuery } from '@tanstack/react-query'
import { Link, useLocation } from 'react-router'
import type { AssessmentsDue } from '../../api/types.ts'
import { Page } from '../../app/Page.tsx'
import { aboutHowLong } from '../../domain/questionnaires.ts'
import { queries } from '../../queries/queries.ts'
import { DoneIcon, LinkButton, Loaded, Progress } from '../../ui/index.ts'
import './assessment.css'

type Occasion = NonNullable<AssessmentsDue['occasion']>

const intros: Record<Occasion, { title: string; text: string }> = {
  onboarding: {
    title: 'First, some questions',
    text: 'Your answers shape your plan. There is no right or wrong, so go with what comes to mind first.',
  },
  week_4: {
    title: 'How are things now?',
    text: 'Four weeks have gone by. Your answers show whether your plan still suits you. It only changes if you want it to.',
  },
  week_8: {
    title: 'How are things now?',
    text: 'Eight weeks have gone by. Your answers show whether your plan still suits you. It only changes if you want it to.',
  },
  monthly: {
    title: 'A quick look back',
    text: 'Once a month, Alice asks how the past weeks have been, to check that your plan still suits you.',
  },
}

const questions = (count: number) => (count === 1 ? '1 question' : `${count} questions`)

function Overview({ due, occasion }: { due: AssessmentsDue; occasion: Occasion }) {
  const copy = useQuery({ ...queries.copy(), enabled: occasion !== 'onboarding' }).data
  const { title, text } = intros[occasion]
  const started = due.itemsAnswered > 0
  const left = due.itemsTotal - due.itemsAnswered
  return (
    <Page title={started ? 'Carry on where you left off' : title}>
      <div className="stack">
        <p className="lead">{(occasion === 'onboarding' ? undefined : copy?.['reassessment.intro']) ?? text}</p>
        <p>
          {started
            ? `${questions(left)} to go, which ${left === 1 ? 'takes' : 'take'} ${aboutHowLong(left)}.`
            : `There ${due.itemsTotal === 1 ? 'is' : 'are'} ${questions(due.itemsTotal)}, and they take ${aboutHowLong(due.itemsTotal)}.`}{' '}
          Every answer is saved, so you can stop whenever you like. Come back within a day to carry on in the middle of a part.
        </p>
      </div>
      {started ? (
        <Progress done={due.itemsAnswered} total={due.itemsTotal} label={`${due.itemsAnswered} of ${questions(due.itemsTotal)} answered`} />
      ) : null}
      <div className="row">
        <LinkButton to={`/questionnaires/${due.next}`}>{started ? 'Carry on' : 'Start'}</LinkButton>
        {occasion === 'onboarding' ? null : (
          <LinkButton to="/" variant="quiet">
            Later
          </LinkButton>
        )}
      </div>
      <section className="stack stack-s" aria-labelledby="parts">
        <h2 id="parts" className="parts-title">
          The parts
        </h2>
        <ol className="parts">
          {due.questionnaires.map((one) => (
            <li key={one.id} className="part" aria-current={one.id === due.next ? 'step' : undefined}>
              <span>{one.title}</span>
              {one.status === 'done' ? (
                <span className="part-done">
                  <DoneIcon size={20} /> Done
                </span>
              ) : (
                <span className="soft small">
                  {one.status === 'in_progress' ? `${one.answered} of ${one.itemCount} answered` : questions(one.itemCount)}
                </span>
              )}
            </li>
          ))}
        </ol>
      </section>
      <p className="soft small">You never get a score or a label from this. Alice only uses your answers to suggest what may suit you.</p>
      {occasion === 'onboarding' ? (
        <p className="soft small">
          Changed your mind? You can withdraw your consent or delete your account under <Link to="/settings/privacy">Privacy and consent</Link>.
        </p>
      ) : null}
    </Page>
  )
}

/** Where someone starts, comes back to, and ends up after a reassessment that doesn't change the plan. */
export function QuestionnairesPage() {
  const due = useQuery(queries.due())
  const plan = useQuery(queries.allocation()).data?.current?.plan
  const finished = (useLocation().state as { finished?: boolean } | null)?.finished === true
  if (due.data?.occasion && due.data.next) return <Overview due={due.data} occasion={due.data.occasion} />
  return (
    <Page title={finished ? 'That’s everything, thank you' : 'Your questions'}>
      <Loaded query={due}>
        {() => (
          <>
            <p className="lead">{!finished
                ? 'There’s nothing to answer at the moment.'
                : plan === 'core_only'
                  ? 'Nothing changes for now. You can choose a weekly plan at any time in the settings.'
                  : 'Your plan stays as it is. You can change it at any time in the settings.'}</p>
            <div>
              <LinkButton to="/">Go to Home</LinkButton>
            </div>
          </>
        )}
      </Loaded>
    </Page>
  )
}
