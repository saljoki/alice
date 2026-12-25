import { useQuery, useQueryClient } from '@tanstack/react-query'
import { type KeyboardEvent, type MouseEvent, useEffect, useId, useRef, useState } from 'react'
import { useNavigate, useParams } from 'react-router'
import { alice } from '../../api/alice.ts'
import { ApiProblem, hasCode } from '../../api/client.ts'
import type { Answers, AssessmentsDue, CompletedQuestionnaire, Questionnaire, Scale } from '../../api/types.ts'
import { moveOn, Redirect, useCovered, useShowHelp } from '../../app/controls.tsx'
import { Page } from '../../app/Page.tsx'
import { AnswerSaver, type SaveState } from '../../domain/answerSaver.ts'
import { afterCompleting, answeredElsewhere, firstUnanswered, isLong, offersHelpWhenUnsent, saysYes, within } from '../../domain/questionnaires.ts'
import { queries } from '../../queries/queries.ts'
import { BackIcon, Button, Card, ChoiceList, Failed, LinkButton, Loaded, Progress, Slider, Status } from '../../ui/index.ts'
import './assessment.css'

/** Long enough to see what was chosen, short enough not to wait for it. */
const showChoiceFor = 160
/** The second tap of a double tap lands on the next question. It isn't an answer to that. */
const doubleTapWithin = 400
const giveUpAfter = 12_000

type Choice = Extract<Scale, { type: 'choice' }>
type Option = Choice['options'][number]

/** The number on the key, when the answers are numbers themselves. Otherwise their place in the list. */
const optionForKey = (options: readonly Option[], key: string): Option | undefined => {
  if (!/^\d$/.test(key)) return undefined
  const numbered = options.every((option) => /^\d/.test(option.label))
  return numbered ? options.find((option) => option.label.startsWith(key)) : options[Number(key) - 1]
}

/** Plain buttons: one press answers and goes on. Arrow keys move between them, number keys choose. */
function Answers({ options, value, labelledBy, onChoose }: { options: readonly Option[]; value: number | undefined; labelledBy: string; onChoose: (value: number) => void }) {
  const shownAt = useRef(0)
  useEffect(() => {
    shownAt.current = performance.now()
  }, [])
  const numbered = options.every((option) => /^\d/.test(option.label))
  return (
    <div className={`answers${options.length > 6 ? ' answers-two' : ''}`} role="group" aria-labelledby={labelledBy}>
      {options.map((option, index) => (
        <button
          key={option.value}
          type="button"
          className="answer"
          aria-pressed={value === option.value}
          onClick={(event: MouseEvent) => {
            if (event.detail > 1 && performance.now() - shownAt.current < doubleTapWithin) return
            onChoose(option.value)
          }}
        >
          <span>{option.label}</span>
          {numbered ? null : (
            <kbd className="answer-key" aria-hidden="true">
              {index + 1}
            </kbd>
          )}
        </button>
      ))}
    </div>
  )
}

const moveBetweenAnswers = (event: KeyboardEvent<HTMLElement>) => {
  const step = event.key === 'ArrowDown' || event.key === 'ArrowRight' ? 1 : event.key === 'ArrowUp' || event.key === 'ArrowLeft' ? -1 : 0
  if (step === 0) return
  const buttons = [...event.currentTarget.querySelectorAll<HTMLElement>('.answer')]
  const current = buttons.indexOf(document.activeElement as HTMLElement)
  event.preventDefault()
  buttons[current === -1 ? (step === 1 ? 0 : buttons.length - 1) : (current + step + buttons.length) % buttons.length]?.focus()
}

type QuestionProps = {
  questionnaire: Questionnaire
  index: number
  value: number | undefined
  sending: boolean
  /** The message about it has its own button to try again. */
  failed: boolean
  onAnswer: (value: number) => void
  onSave: (value: number) => void
  onNext: () => void
  onBack: (() => void) | null
}

function Question({ questionnaire, index, value, sending, failed, onAnswer, onSave, onNext, onBack }: QuestionProps) {
  const { scale, items, instruction, recall } = questionnaire
  const item = items[index]
  const id = useId()
  const heading = useRef<HTMLHeadingElement>(null)
  const leaving = useRef(false)
  const [missing, setMissing] = useState(false)
  useEffect(() => {
    heading.current?.focus({ preventScroll: true })
    window.scrollTo({ top: 0 })
  }, [])
  if (!item) return null

  const choose = (chosen: number) => {
    if (leaving.current || sending) return
    leaving.current = true
    onAnswer(chosen)
    setTimeout(() => {
      leaving.current = false
      onNext()
    }, showChoiceFor)
  }
  const onKeyDown = (event: KeyboardEvent<HTMLElement>) => {
    if (scale.type !== 'choice' || event.repeat || event.ctrlKey || event.metaKey || event.altKey) return
    const option = optionForKey(scale.options, event.key)
    if (option) choose(option.value)
    else moveBetweenAnswers(event)
  }
  const goOn = () => {
    if (value === undefined) setMissing(true)
    else onNext()
  }
  const error = missing && value === undefined ? 'Choose an answer to go on.' : null

  return (
    // The keys work only while the focus is on the question, so they never get in the way of anything else.
    // oxlint-disable-next-line jsx-a11y/no-noninteractive-element-interactions
    <section className="question" aria-labelledby={id} onKeyDown={onKeyDown}>
      <div className="question-text">
        {recall ? <p className="recall">{recall}</p> : null}
        <h2 id={id} ref={heading} tabIndex={-1}>
          {item.text}
        </h2>
        {isLong(questionnaire) ? null : <p className="soft">{instruction}</p>}
      </div>
      {scale.type === 'choice' ? <Answers options={scale.options} value={value} labelledBy={id} onChoose={choose} /> : null}
      {scale.type === 'slider' ? (
        <Slider
          label={<span className="visually-hidden">{item.text}</span>}
          min={scale.min}
          max={scale.max}
          minLabel={scale.minLabel}
          maxLabel={scale.maxLabel}
          value={value ?? null}
          error={error}
          onChange={onAnswer}
          onSettled={onSave}
        />
      ) : null}
      {scale.type === 'yes_no' ? (
        <ChoiceList
          legend={item.text}
          legendHidden
          options={[
            { value: 1, label: 'Yes' },
            { value: 0, label: 'No' },
          ]}
          value={value ?? null}
          onChange={onAnswer}
          error={error}
        />
      ) : null}
      <div className="question-steps">
        {onBack ? (
          <Button variant="secondary" onClick={onBack}>
            <BackIcon size={20} />
            Back
          </Button>
        ) : (
          <LinkButton variant="secondary" to="/questionnaires">
            <BackIcon size={20} />
            Overview
          </LinkButton>
        )}
        {!failed && (scale.type !== 'choice' || value !== undefined) ? (
          <Button busy={sending} onClick={goOn}>
            {sending ? 'Saving' : scale.type === 'choice' ? 'Next' : 'Continue'}
          </Button>
        ) : null}
      </div>
    </section>
  )
}

function FirstPage({ questionnaire: { title, instruction, recall, items, scale }, onStart }: { questionnaire: Questionnaire; onStart: () => void }) {
  const heading = useRef<HTMLHeadingElement>(null)
  useEffect(() => heading.current?.focus({ preventScroll: true }), [])
  return (
    <section className="question">
      <div className="question-text">
        {recall && recall !== title ? <p className="recall">{recall}</p> : null}
        <h2 ref={heading} tabIndex={-1}>
          {title}
        </h2>
        <p className="lead">{instruction}</p>
        <p className="soft">{items.length} questions, one at a time.{scale.type === 'choice' ? ' One tap answers and takes you to the next.' : null}</p>
      </div>
      <div className="question-steps">
        <LinkButton variant="secondary" to="/questionnaires">
          <BackIcon size={20} />
          Overview
        </LinkButton>
        <Button onClick={onStart}>Start</Button>
      </div>
    </section>
  )
}

/** Calm on purpose: nothing went wrong that the user has to worry about. */
function Unsent({ onRetry }: { onRetry: () => void }) {
  const retry = useRef<HTMLDivElement>(null)
  // The button that was pressed is gone, so the focus moves to the one that takes its place.
  useEffect(() => retry.current?.querySelector('button')?.focus(), [])
  return (
    <Status>
      <p>Your answers haven’t reached Alice yet. They’re still here, so nothing is lost. Check your connection, then try again.</p>
      <div ref={retry}>
        <Button variant="secondary" onClick={onRetry}>
          Try again
        </Button>
      </div>
    </Status>
  )
}

type Phase = { name: 'asking' } | { name: 'sending' } | { name: 'failed' } | { name: 'done'; result: CompletedQuestionnaire }

function Questions({ questionnaire, due }: { questionnaire: Questionnaire; due: AssessmentsDue }) {
  const client = useQueryClient()
  const navigate = useNavigate()
  const showHelp = useShowHelp()
  const covered = useCovered()
  const [answers, setAnswers] = useState<Answers>(questionnaire.answers)
  const [index, setIndex] = useState(() => {
    const open = firstUnanswered(questionnaire, questionnaire.answers)
    if (open === 0 && isLong(questionnaire)) return -1
    return open === -1 ? questionnaire.items.length - 1 : open
  })
  const [saveState, setSaveState] = useState<SaveState>('saved')
  /** Reading anything again finds out why the backend refuses, and leads to the sign-in or the locked screen. */
  const checkAccess = (error: unknown) => {
    if (hasCode(error, 'signed_out', 'consent_required', 'account_locked')) void client.invalidateQueries({ queryKey: queries.due().queryKey })
  }
  const saveAnswers = (some: Answers) =>
    alice.saveAnswers(questionnaire.id, some).catch((error: unknown) => {
      checkAccess(error)
      throw error
    })
  const [saver] = useState(() => new AnswerSaver(saveAnswers, setSaveState))
  const [phase, setPhase] = useState<Phase>({ name: 'asking' })
  const helpShown = useRef(false)
  const helpOpened = useRef(false)
  const left = useRef(false)
  // The state may lag behind the answer that was just given.
  const latest = useRef(answers)

  const answer = (value: number) => {
    const item = questionnaire.items[index]
    if (!item) return
    latest.current = { ...latest.current, [item.id]: value }
    setAnswers(latest.current)
  }
  const save = (value: number) => {
    const item = questionnaire.items[index]
    // The answer to the safety question is sent once, when it is final. It is never kept as an answer (D-41).
    if (item && questionnaire.scale.type !== 'yes_no') saver.add(item.id, value)
  }

  const send = async () => {
    setPhase({ name: 'sending' })
    if (saysYes(questionnaire, latest.current) && !helpShown.current) {
      helpShown.current = true
      void showHelp()
    }
    try {
      const complete = async () => {
        await saver.stop()
        const sent = latest.current
        return { sent, result: await alice.completeQuestionnaire(questionnaire.id, sent) }
      }
      const { sent, result } = await within(giveUpAfter, complete())
      // A No may have become a Yes in the meantime. The last answer is the one that counts.
      if (latest.current === sent) setPhase({ name: 'done', result })
      else await send()
    } catch (error) {
      if (error instanceof ApiProblem && hasCode(error, 'unanswered')) {
        const open = questionnaire.items.findIndex((item) => error.missing.includes(item.id))
        latest.current = Object.fromEntries(Object.entries(latest.current).filter(([id]) => !error.missing.includes(id)))
        setAnswers(latest.current)
        setIndex(Math.max(open, 0))
        setPhase({ name: 'asking' })
      } else if (hasCode(error, 'not_due')) {
        // Finished in another window.
        setPhase({ name: 'done', result: { next: null, safety: null, finished: false } })
      } else {
        checkAccess(error)
        setPhase({ name: 'failed' })
      }
    }
  }
  const next = () => {
    if (index + 1 < questionnaire.items.length) return setIndex(index + 1)
    const open = firstUnanswered(questionnaire, latest.current)
    if (open === -1) void send()
    else setIndex(open)
  }

  // Goes on once the answers have arrived, but never while help lies on top: that would close it. Help appears a moment
  // after it was asked for, and in Safari the answers can be quicker.
  useEffect(() => {
    if (covered) helpOpened.current = helpShown.current
    const helpOnItsWay = helpShown.current && !helpOpened.current
    if (phase.name !== 'done' || covered || helpOnItsWay || left.current) return
    left.current = true
    const goOn = async ({ next: following, safety, finished }: CompletedQuestionnaire) => {
      let target = following ? `/questionnaires/${following}` : '/questionnaires'
      if (following) {
        client.setQueryData(queries.due().queryKey, afterCompleting(due, questionnaire.id, following))
      } else {
        const allocation = await client.fetchQuery({ ...queries.allocation(), staleTime: 0 }).catch(() => null)
        // Home reads it again when it couldn't be read here.
        if (allocation === null) target = '/'
        else if (allocation.offer) target = '/your-plan'
        await client.refetchQueries({ queryKey: queries.due().queryKey })
      }
      if (safety?.display === 'card') void client.invalidateQueries({ queryKey: queries.safetyCard().queryKey })
      if (safety?.display === 'screen' && !helpShown.current) await showHelp({ over: target === '/questionnaires' ? '/' : target })
      else await moveOn(() => navigate(target, { replace: true, state: finished ? { finished } : null }))
    }
    void goOn(phase.result)
  }, [client, covered, due, navigate, phase, questionnaire.id, showHelp])

  const sending = phase.name === 'sending' || phase.name === 'done'
  const back = () => {
    if (sending) return
    setPhase({ name: 'asking' })
    setIndex(index - 1)
  }
  const long = isLong(questionnaire)
  const elsewhere = answeredElsewhere(due, questionnaire.id)
  const number = elsewhere + index + 1
  return (
    <div className="form-stack">
      <Progress
        done={index === -1 ? elsewhere : number - 1}
        total={due.itemsTotal}
        label={index === -1 ? `${elsewhere} of ${due.itemsTotal} questions answered` : `Question ${number} of ${due.itemsTotal}`}
      />
      {index === -1 ? (
        <FirstPage questionnaire={questionnaire} onStart={() => setIndex(0)} />
      ) : (
        <Question
          key={index}
          questionnaire={questionnaire}
          index={index}
          value={answers[questionnaire.items[index]?.id ?? '']}
          sending={sending}
          failed={phase.name === 'failed'}
          onAnswer={(value) => {
            answer(value)
            if (questionnaire.scale.type === 'choice') save(value)
          }}
          onSave={save}
          onNext={next}
          onBack={index > 0 || long ? back : null}
        />
      )}
      {phase.name === 'failed' ? (
        <Unsent onRetry={() => void send()} />
      ) : saveState === 'failed' ? (
        <Status>You seem to be offline. Carry on, and Alice will save your answers with the next one.</Status>
      ) : null}
      {phase.name === 'failed' && offersHelpWhenUnsent(questionnaire) ? (
        <Card tone="help" labelledBy="help-offer">
          <h2 id="help-offer">Would it help to talk to someone?</h2>
          <p>If things feel hard right now, you can speak to someone today. This works without Alice.</p>
          <div>
            <Button variant="secondary" onClick={() => void showHelp()}>
              See who you can talk to
            </Button>
          </div>
        </Card>
      ) : null}
      {questionnaire.draftWording ? (
        <Status tone="draft">This wording is a draft and still being checked.</Status>
      ) : null}
    </div>
  )
}

function Screen({ id }: { id: string }) {
  const due = useQuery(queries.due())
  const questionnaire = useQuery(queries.questionnaire(id))
  // The order is fixed. Only the first look counts: afterwards, this screen itself moves on.
  const [following] = useState(() => (due.data ? due.data.next : id))
  if (following !== id) return <Redirect to={following ? `/questionnaires/${following}` : '/questionnaires'} />
  if (hasCode(questionnaire.error, 'not_found', 'not_due')) {
    return <Redirect to="/questionnaires" />
  }
  if (due.isError && !due.data) return <Failed error={due.error} onRetry={() => void due.refetch()} />
  return (
    <Loaded query={questionnaire}>{(data) => (due.data ? <Questions questionnaire={data} due={due.data} /> : null)}</Loaded>
  )
}

/**
 * One question at a time: the quickest way with one thumb, and the easiest one to follow. The name of the tab stays
 * neutral, because browsers keep it in their history.
 */
export function QuestionnairePage() {
  const { questionnaireId = '' } = useParams()
  return (
    <Page title="Your questions" titleHidden>
      <Screen key={questionnaireId} id={questionnaireId} />
    </Page>
  )
}
