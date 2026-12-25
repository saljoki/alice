import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useRef, useState } from 'react'
import { Link } from 'react-router'
import { alice } from '../../api/alice.ts'
import { hasCode } from '../../api/client.ts'
import { Page } from '../../app/Page.tsx'
import { deviceTimeZone } from '../../domain/dates.ts'
import { queries } from '../../queries/queries.ts'
import { Button, Loaded, problemText, Status } from '../../ui/index.ts'
import { CodeForm, EmailForm } from '../onboarding/EmailCode.tsx'
import { ConfirmItsYou } from './ConfirmItsYou.tsx'
import { DeleteAccount } from './DeleteAccount.tsx'
import { SignOut } from './SignOut.tsx'
import './settings.css'

type Step =
  | { name: 'shown' }
  | { name: 'address'; start: string }
  | { name: 'confirm'; newEmail: string }
  | { name: 'code'; newEmail: string }
  | { name: 'changed' }

function EmailAddress({ email, onStep }: { email: string; onStep: () => void }) {
  const client = useQueryClient()
  const [step, showStep] = useState<Step>({ name: 'shown' })
  const setStep = (next: Step) => {
    showStep(next)
    onStep()
  }
  /** The backend wants a sign-in from the last few minutes, for the first code and for every new one. */
  const requestCode = async (newEmail: string) => {
    try {
      await alice.requestEmailChange(newEmail)
    } catch (error) {
      if (hasCode(error, 'fresh_sign_in_required')) setStep({ name: 'confirm', newEmail })
      throw error
    }
  }
  const confirmed = useMutation({
    mutationFn: requestCode,
    onSuccess: (_, newEmail) => setStep({ name: 'code', newEmail }),
    onError: (error, newEmail) => {
      if (!hasCode(error, 'fresh_sign_in_required')) setStep({ name: 'address', start: newEmail })
    },
  })
  switch (step.name) {
    case 'address':
      return (
        <>
          {confirmed.isError ? <Status tone="error">{problemText(confirmed.error)}</Status> : null}
          <EmailForm
            label="Your new email address"
            hint="We’ll send a code there, to check that it reaches you."
            startWith={step.start}
            send={(newEmail) => {
              confirmed.reset()
              return requestCode(newEmail)
            }}
            onSent={(newEmail) => setStep({ name: 'code', newEmail })}
          />
          <div>
            <Button
              variant="quiet"
              onClick={() => {
                confirmed.reset()
                setStep({ name: 'shown' })
              }}
            >
              Keep the address I have
            </Button>
          </div>
        </>
      )
    case 'confirm':
      // The code that was entered is used up. A second press would only be refused.
      if (confirmed.isPending) return <p role="status">Sending a code to {step.newEmail}</p>
      return (
        <>
          <ConfirmItsYou
            button="Change my email address"
            why="Whoever has your email address can open your account, so we check before we change it."
            then={`As soon as you enter it, we send a second code to ${step.newEmail}.`}
            onConfirmed={() => {
              onStep()
              confirmed.mutate(step.newEmail)
            }}
            onCancel={() => setStep({ name: 'shown' })}
          />
          <p className="small soft">
            You can’t read your email there any more? <Link to="/support">Get in touch</Link>.
          </p>
        </>
      )
    case 'code':
      return (
        <CodeForm
          email={step.newEmail}
          verify={alice.confirmEmailChange}
          send={requestCode}
          onOtherAddress={() => setStep({ name: 'address', start: step.newEmail })}
          refusal={(error) => (hasCode(error, 'email_in_use') ? 'Another account already uses this address. Choose a different one.' : null)}
          onVerified={(identity) => {
            client.setQueryData(queries.identity().queryKey, identity)
            setStep({ name: 'changed' })
          }}
        />
      )
    default:
      return (
        <>
          <p className="address">{email}</p>
          {step.name === 'changed' ? (
            <Status tone="success">
              <p>That’s your new address. Use it the next time you sign in. We’ve signed you out on your other devices.</p>
            </Status>
          ) : null}
          <div>
            <Button variant="secondary" onClick={() => setStep({ name: 'address', start: '' })}>
              Change my email address
            </Button>
          </div>
        </>
      )
  }
}

const zoneName = (zone: string) => (zone.split('/').at(-1) ?? zone).replaceAll('_', ' ')

/** Days, check-ins and the weekly plan follow it, so someone who moved can take their days along. */
function TimeZone({ timeZone }: { timeZone: string }) {
  const client = useQueryClient()
  const heading = useRef<HTMLHeadingElement>(null)
  const [device] = useState(() => deviceTimeZone())
  const change = useMutation({
    mutationFn: () => alice.saveTimeZone(device),
    onSuccess: (me) => {
      client.setQueryData(queries.me().queryKey, me)
      for (const key of ['checkins', 'week', 'programmes']) void client.invalidateQueries({ queryKey: [key] })
      // The button that was pressed goes.
      heading.current?.focus()
    },
  })
  return (
    <section className="stack" aria-labelledby="zone">
      <h2 id="zone" ref={heading} tabIndex={-1} className="quiet-focus">
        Your time zone
      </h2>
      <p>Your days start and end at midnight in {zoneName(timeZone)}.</p>
      {change.isError ? <Status tone="error">{problemText(change.error)}</Status> : null}
      {change.isSuccess ? (
        <Status tone="success">
          <p>Saved. Your days follow {zoneName(timeZone)} time now.</p>
        </Status>
      ) : null}
      {device === timeZone ? null : (
        <div>
          <Button variant="secondary" busy={change.isPending} onClick={() => change.mutate()}>
            Use {zoneName(device)}, as on this device
          </Button>
        </div>
      )}
    </section>
  )
}

export function AccountPage() {
  const identity = useQuery(queries.identity())
  const timeZone = useQuery(queries.me()).data?.timeZone
  // Every step of changing the address replaces the last one, so the focus goes to what they have in common.
  const heading = useRef<HTMLHeadingElement>(null)
  return (
    <Page title="Your account">
      <div className="settings">
        <section className="stack" aria-labelledby="email">
          <h2 id="email" ref={heading} tabIndex={-1} className="quiet-focus">
            Email address
          </h2>
          <Loaded query={identity}>{({ email }) => <EmailAddress email={email} onStep={() => heading.current?.focus()} />}</Loaded>
        </section>
        {timeZone ? <TimeZone timeZone={timeZone} /> : null}
        <section className="stack" aria-labelledby="leave">
          <h2 id="leave">Sign out</h2>
          <p>You’ll need a new code from your email to come back in.</p>
          <SignOut />
          <p>Lost a phone, or still signed in on a shared computer? You can end every session at once.</p>
          <SignOut everywhere />
        </section>
        <section className="stack" aria-labelledby="delete">
          <h2 id="delete">Delete your account</h2>
          <p>
            Your account closes at once, and everything in it is deleted within 30 days. You can{' '}
            <Link to="/settings/privacy">download your data</Link> first, or read <Link to="/account-deletion">what gets deleted</Link>.
          </p>
          <DeleteAccount />
        </section>
      </div>
    </Page>
  )
}
