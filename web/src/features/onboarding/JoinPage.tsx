import { useMutation, useQueryClient } from '@tanstack/react-query'
import { type FormEvent, type ReactNode, useState } from 'react'
import { Link, useLocation, useSearchParams } from 'react-router'
import { alice } from '../../api/alice.ts'
import { hasCode } from '../../api/client.ts'
import type { ConsentDecision, ConsentType } from '../../api/types.ts'
import { moveOn } from '../../app/controls.tsx'
import { Page } from '../../app/Page.tsx'
import { ageAnswer } from '../../domain/age.ts'
import { consentTexts } from '../../domain/consentTexts.ts'
import { deviceTimeZone } from '../../domain/dates.ts'
import { startSession } from '../../queries/queries.ts'
import { Button, Checkbox, ChoiceList, LinkButton, Loading, problemText, Status, TextField } from '../../ui/index.ts'
import { HelpList } from '../help/HelpPage.tsx'
import { EmailForm, SignInCodeForm } from './EmailCode.tsx'
import { forgetDraft, type JoinDraft, type JoinStep, keepDraft, reachableStep, readDraft, withSent } from './joinDraft.ts'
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
 * What the server may still hold about someone who can't join. A nightly job deletes what stays for `days`: the address
 * (one_time_code and pending_signup in config/retention.yaml) and an account that was only half created.
 */
type Left = 'nothing' | 'days' | 'account'

/** Nothing stays in the browser (D-30). */
const TooYoungStep = ({ left }: { left: Left }) => (
  <Page title="Alice is for people aged 18 and over">
    <div className="stack">
      <p className="lead">Thank you for telling us. Alice was made for adults, so you can’t join yet.</p>
      <p>If something is on your mind, you don’t have to wait to talk to someone. Here is who you can call or text now.</p>
    </div>
    <HelpList />
    <p className="soft">
      {left === 'nothing' ? 'We haven’t kept anything you entered.' : null}
      {left === 'days' ? 'Your email address and anything else that reached us will be gone within 3 days at the latest.' : null}
      {left === 'account' ? (
        <>
          An account was already set up with your email address. You can <Link to="/account-deletion">have it deleted</Link>.
        </>
      ) : null}
    </p>
  </Page>
)

const Step = ({ title, children }: { title: string; children: ReactNode }) => (
  <Page title={title}>
    <div className="form-stack">{children}</div>
  </Page>
)

/**
 * What had reached the server before someone was refused. `sign_up`: one confirmed address and nothing else, so giving up
 * the sign-up deletes everything. Kept with the entry in the browser's history, because a page can be loaded again.
 */
type RefusedState = { sent: 'nothing' | 'sign_up' | 'more' } | null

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

  const keep = (changed: JoinDraft) => {
    setDraft(changed)
    keepDraft(changed)
    return changed
  }
  const go = (next: JoinStep, change: Partial<JoinDraft> = {}, replace = false) => {
    const changed = keep({ ...draft, ...change })
    void moveOn(() => setParams({ step: next }, { replace }))
    return changed
  }
  const abandon = useMutation({ mutationFn: alice.abandonSignup })
  const refuse = ({ sent = [], signupToken }: JoinDraft, triedToCreate: boolean) => {
    setDraft({})
    forgetDraft()
    if (signupToken) abandon.mutate(signupToken)
    else abandon.reset()
    const state: RefusedState = { sent: sent.length === 0 ? 'nothing' : signupToken && sent.length === 1 && !triedToCreate ? 'sign_up' : 'more' }
    void moveOn(() => setParams({ step: 'too-young' }, { replace: true, state }))
  }
  const left = (): Left => {
    if (hasCode(abandon.error, 'account_exists')) return 'account'
    return !refused || refused.sent === 'nothing' || (refused.sent === 'sign_up' && abandon.isSuccess) ? 'nothing' : 'days'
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
      // They went back and were refused while this was on its way.
      if (step === 'too-young') return
      // The server checks the age before it stores anything.
      if (hasCode(error, 'under_18')) refuse(sent, false)
      if (!hasCode(error, 'invalid_signup_token')) return
      setTooLate(true)
      const { signupToken: _, ...rest } = draft
      keep(rest)
      void moveOn(() => setParams({ step: 'email' }, { replace: true }))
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
            if (answer === 'too_young') refuse(draft, !create.isIdle)
            else if (answer === 'ask_turned_18') go('turned-18', { birthYear, turned18: undefined })
            else afterAge({ birthYear, turned18: false })
          }}
        />
      )
    case 'turned-18':
      return <Turned18Step key={step} onDone={(turned18) => (turned18 ? afterAge({ turned18 }) : refuse(draft, !create.isIdle))} />
    case 'too-young':
      return <TooYoungStep key={step} left={left()} />
    case 'email':
      return (
        <Step key={step} title="What’s your email address?">
          {tooLate ? <Status>That took a little long, so your address needs to be confirmed again.</Status> : null}
          <EmailForm
            startWith={draft.email}
            hint="We send you a code to sign in with. There is no password to remember."
            onSend={(address) => keep(withSent(draft, address))}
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
