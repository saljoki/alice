import { useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { Link, useLocation, useSearchParams } from 'react-router'
import { moveOn } from '../../app/controls.tsx'
import { Page } from '../../app/Page.tsx'
import { startSession } from '../../queries/queries.ts'
import { Button, LinkButton, Status } from '../../ui/index.ts'
import { EmailForm, SignInCodeForm } from './EmailCode.tsx'
import { forgetDraft, keepDraft, readDraft, withSent } from './joinDraft.ts'
import './onboarding.css'

/** `devicesLeft`: someone wanted to sign out everywhere, but this device was signed out already. */
export type SignInState = { devicesLeft: boolean } | null

/** The step is in the address and the email in the tab, so a reload while someone looks up the code changes nothing. */
export function SignInPage() {
  const client = useQueryClient()
  const [params, setParams] = useSearchParams()
  const devicesLeft = (useLocation().state as SignInState)?.devicesLeft === true
  const [email, setEmail] = useState(() => readDraft().email ?? '')
  const step = email === '' ? 'email' : params.get('step')
  if (step !== 'code' && step !== 'no-account') {
    return (
      <Page key="email" title="Welcome back">
        <div className="form-stack">
          {devicesLeft ? (
            <Status tone="error">
              You were already signed out here, so your other devices may still be signed in. Sign in, then choose ‘Sign out on all
              devices’ again in your account settings.
            </Status>
          ) : null}
          <EmailForm
            startWith={email}
            hint="The one you joined with. We’ll send you a code."
            onSend={(address) => keepDraft(withSent(readDraft(), address))}
            onSent={(address) => {
              setEmail(address)
              keepDraft({ ...readDraft(), email: address, signupToken: undefined })
              void moveOn(() => setParams({ step: 'code' }))
            }}
          />
          <p>
            New here? <Link to="/join">Get started</Link>
          </p>
        </div>
      </Page>
    )
  }
  if (step === 'code') {
    return (
      <Page key={step} title="Check your email">
        <SignInCodeForm
          email={email}
          onOtherAddress={() => setParams({})}
          onVerified={(result) => {
            if (result.status === 'signed_in') {
              forgetDraft()
              startSession(client, { signedIn: true })
            } else {
              keepDraft({ ...readDraft(), email, signupToken: result.signupToken })
              void moveOn(() => setParams({ step: 'no-account' }, { replace: true }))
            }
          }}
        />
      </Page>
    )
  }
  return (
    <Page key={step} title="You’re new here">
      <div className="form-stack">
        <p>
          There’s no account for <strong className="address">{email}</strong> yet. You can create one now, without another
          code. If you joined with a different address, sign in with that one.
        </p>
        <div className="row">
          <LinkButton to="/join">Create an account</LinkButton>
          <Button variant="secondary" onClick={() => {
              setEmail('')
              setParams({})
            }}>
            Use another address
          </Button>
        </div>
      </div>
    </Page>
  )
}
