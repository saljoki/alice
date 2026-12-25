import { useMutation, useQueryClient } from '@tanstack/react-query'
import { type FormEvent, type ReactNode, useState } from 'react'
import { Link, useLocation, useSearchParams } from 'react-router'
import { alice } from '../../api/alice.ts'
import { hasCode } from '../../api/client.ts'
import type { ConsentDecision, ConsentType } from '../../api/types.ts'
import { Page } from '../../app/Page.tsx'
import { ageAnswer } from '../../domain/age.ts'
import { consentTexts } from '../../domain/consentTexts.ts'
import { deviceTimeZone } from '../../domain/dates.ts'
import { startSession } from '../../queries/queries.ts'
import { Button, Checkbox, ChoiceList, LinkButton, Loading, problemText, Status, TextField } from '../../ui/index.ts'
import { HelpList } from '../help/HelpPage.tsx'
import { EmailForm, SignInCodeForm } from './EmailCode.tsx'
import { forgetDraft, type JoinDraft, type JoinStep, keepDraft, reachableStep, readDraft } from './joinDraft.ts'
import { useFocusOnError } from './useFocusOnError.ts'
import './onboarding.css'

function ConsentStep({ given, onDone }: { given: ConsentDecision[] | undefined; onDone: (consents: ConsentDecision[]) => void }) {
  const [ticked, setTicked] = useState<ReadonlySet<ConsentType>>(
    () => new Set(given?.filter((one) => one.given).map((one) => one.type)),
  )
  const [attempt, setAttempt] = useState(0)
  const form = useFocusOnError<HTMLFormElement>(attempt)
  const missing = consentTexts.some((one) => one.required && !ticked.has(one.type))
  const tick = (type: ConsentType, on: boolean) =>
    setTicked((before) => new Set(on ? [...before, type] : [...before].filter((one) => one !== type)))
  const submit = (event: FormEvent) => {
    event.preventDefault()
    if (missing) return setAttempt(attempt + 1)
    onDone(consentTexts.map(({ type, version }) => ({ type, given: ticked.has(type), wordingVersion: version })))
  }
  return (
    <Page title="Your data, your choice">
      <form ref={form} className="form-stack" onSubmit={submit} noValidate>
        <p>
          Alice needs your agreement to both before you can start. You can read more in the <Link to="/privacy">privacy notice</Link> and the <Link to="/terms">terms of use</Link>.
        </p>
        <div className="stack">
          {consentTexts.map(({ type, required, title, text }) => (
            <Checkbox
              key={type}
              label={required ? title : `${title} (optional)`}
              hint={text}
              checked={ticked.has(type)}
              onChange={(on) => tick(type, on)}
              error={attempt > 0 && required && !ticked.has(type) ? 'Alice can’t work without this. Tick it if you agree.' : null}
            />
          ))}
        </div>
        <div className="row">
          <Button type="submit">Continue</Button>
          <LinkButton to="/welcome" variant="quiet">
            Not now
          </LinkButton>
        </div>
      </form>
    </Page>
  )
}

function BirthYearStep({ entered, onDone }: { entered: number | undefined; onDone: (birthYear: number) => void }) {
  const [year, setYear] = useState(entered === undefined ? '' : String(entered))
  const [attempt, setAttempt] = useState(0)
  const [problem, setProblem] = useState<string | null>(null)
  const form = useFocusOnError<HTMLFormElement>(attempt)
  const submit = (event: FormEvent) => {
    event.preventDefault()
    if (year.length === 4 && ageAnswer(Number(year), new Date().getFullYear()) !== 'not_a_year') return onDone(Number(year))
    setProblem('Enter the year with four digits, for example 1984.')
    setAttempt(attempt + 1)
  }
  return (
    <Page title="What year were you born?">
      <form ref={form} className="form-stack" onSubmit={submit} noValidate>
        <TextField
          label="Year of birth"
          hint="Alice only keeps the year."
          error={problem}
          width="short"
          inputMode="numeric"
          autoComplete="bday-year"
          maxLength={4}
          value={year}
          onChange={(event) => setYear(event.target.value.replace(/\D/g, ''))}
        />
        <div>
          <Button type="submit">Continue</Button>
        </div>
      </form>
    </Page>
  )
}

function Turned18Step({ onDone }: { onDone: (turned18: boolean) => void }) {
  const [answer, setAnswer] = useState<'yes' | 'no' | null>(null)
  const [attempt, setAttempt] = useState(0)
  const form = useFocusOnError<HTMLFormElement>(attempt)
  const submit = (event: FormEvent) => {
    event.preventDefault()
    if (answer) onDone(answer === 'yes')
    else setAttempt(attempt + 1)
  }
  return (
    <Page title="Have you already turned 18?">
      <form ref={form} className="form-stack" onSubmit={submit} noValidate>
        <ChoiceList
          legend="Have you already turned 18?"
          legendHidden
          options={[
            { value: 'yes', label: 'Yes' },
            { value: 'no', label: 'Not yet' },
          ]}
          value={answer}
          onChange={setAnswer}
          error={attempt > 0 && !answer ? 'Choose one of the two.' : null}
        />
        <div>
          <Button type="submit">Continue</Button>
        </div>
      </form>
    </Page>
  )
}

/**
 * Nothing stays in the browser (D-30).
 *
 * @param addressLeft an address was sent earlier and may still be stored. If it wasn't confirmed, or can't be deleted
 * now, a nightly job does it (one_time_code and pending_signup in config/retention.yaml)
 */
const TooYoungStep = ({ addressLeft }: { addressLeft: boolean }) => (
  <Page title="Alice is for people aged 18 and over">
    <div className="stack">
      <p className="lead">Thank you for telling us. Alice was made for adults, so you can’t join yet.</p>
      <p>If something is on your mind, you don’t have to wait to talk to someone. Here is who you can call or text now.</p>
    </div>
    <HelpList />
    <p className="soft">
      {addressLeft
        ? 'Your email address will be gone within 3 days at the latest. We haven’t kept anything else you entered.'
        : 'We haven’t kept anything you entered.'}
    </p>
  </Page>
)

const Step = ({ title, children }: { title: string; children: ReactNode }) => (
  <Page title={title}>
    <div className="form-stack">{children}</div>
  </Page>
)

/** Kept with the entry in the browser's history, so that a reload doesn't change what the screen says. */
type RefusedState = { addressSent: boolean } | null

/**
 * Consent and age first, and only then an address: nothing leaves the browser before the age check passes (D-30, D-31).
 * Only someone who tried to sign in first, or went back to another year, has sent an address by then.
 */
export function JoinPage() {
  const client = useQueryClient()
  const [params, setParams] = useSearchParams()
  const [draft, setDraft] = useState(readDraft)
  const [tooLate, setTooLate] = useState(false)
  const step = reachableStep(params.get('step'), draft)
  const refused = useLocation().state as RefusedState

  const go = (next: JoinStep, change: Partial<JoinDraft> = {}, replace = false) => {
    const changed = { ...draft, ...change }
    setDraft(changed)
    keepDraft(changed)
    setParams({ step: next }, { replace })
    return changed
  }
  const abandon = useMutation({ mutationFn: alice.abandonSignup })
  const refuse = ({ email, signupToken }: JoinDraft) => {
    setDraft({})
    forgetDraft()
    if (signupToken) abandon.mutate(signupToken)
    else abandon.reset()
    setParams({ step: 'too-young' }, { replace: true, state: { addressSent: email !== undefined } satisfies RefusedState })
  }

  const create = useMutation({
    mutationFn: ({ signupToken, birthYear, turned18, consents }: Required<JoinDraft>) =>
      alice.createAccount({
        signupToken,
        birthYear,
        turned18,
        consents,
        timeZone: deviceTimeZone(),
      }),
    onSuccess: (me) => {
      forgetDraft()
      startSession(client, { signedIn: true }, me)
    },
    onError: (error, sent) => {
      if (hasCode(error, 'under_18')) refuse(sent)
      if (!hasCode(error, 'invalid_signup_token')) return
      setTooLate(true)
      const { signupToken: _, ...rest } = draft
      setDraft(rest)
      keepDraft(rest)
      setParams({ step: 'email' }, { replace: true })
    },
  })

  /** Someone who tried to sign in first has already confirmed their address. */
  const afterAge = (change: Partial<JoinDraft>) => {
    const { signupToken } = draft
    const changed = go(signupToken ? 'code' : 'email', change)
    if (signupToken) create.mutate(changed as Required<JoinDraft>)
  }

  switch (step) {
    case 'consent':
      return <ConsentStep key={step} given={draft.consents} onDone={(consents) => go('birth-year', { consents })} />
    case 'birth-year':
      return (
        <BirthYearStep
          key={step}
          entered={draft.birthYear}
          onDone={(birthYear) => {
            const answer = ageAnswer(birthYear, new Date().getFullYear())
            if (answer === 'too_young') refuse(draft)
            else if (answer === 'ask_turned_18') go('turned-18', { birthYear, turned18: undefined })
            else afterAge({ birthYear, turned18: false })
          }}
        />
      )
    case 'turned-18':
      return <Turned18Step key={step} onDone={(turned18) => (turned18 ? afterAge({ turned18 }) : refuse(draft))} />
    case 'too-young':
      return <TooYoungStep key={step} addressLeft={refused?.addressSent === true && !abandon.isSuccess} />
    case 'email':
      return (
        <Step key={step} title="What’s your email address?">
          {tooLate ? <Status>That took a little long, so your address needs to be confirmed again.</Status> : null}
          <EmailForm
            startWith={draft.email}
            hint="We send you a code to sign in with. There is no password to remember."
            onSent={(email) => {
              setTooLate(false)
              // A confirmation belongs to the address it was given for.
              go('code', { email, signupToken: undefined })
            }}
          />
        </Step>
      )
    case 'code':
      if (draft.signupToken) {
        return (
          <Step key="create" title="Setting up your account">
            {create.isError ? (
              <>
                <Status tone="error">{hasCode(create.error, 'offline') ? problemText(create.error) : 'We couldn’t set up your account just now. Try again in a moment.'}</Status>
                <div>
                  <Button onClick={() => create.mutate(draft as Required<JoinDraft>)}>Try again</Button>
                </div>
              </>
            ) : create.isPending || create.isSuccess ? (
              <Loading label="One moment" />
            ) : (
              <>
                <p>Your address is confirmed. One more step and you’re in.</p>
                <div>
                  <Button onClick={() => create.mutate(draft as Required<JoinDraft>)}>Create my account</Button>
                </div>
              </>
            )}
          </Step>
        )
      }
      return (
        <Step key={step} title="Check your email">
          <SignInCodeForm
            email={draft.email ?? ''}
            onOtherAddress={() => go('email')}
            onVerified={(result) => {
              if (result.status === 'signed_in') {
                forgetDraft()
                startSession(client, { signedIn: true })
              } else {
                create.mutate(go('code', { signupToken: result.signupToken }, true) as Required<JoinDraft>)
              }
            }}
          />
        </Step>
      )
  }
}
