import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { type FormEvent, type ReactNode, useState } from 'react'
import { Link } from 'react-router'
import { alice } from '../../api/alice.ts'
import type { Consent, Me } from '../../api/types.ts'
import { Page } from '../../app/Page.tsx'
import type { ConsentText } from '../../domain/content.ts'
import { consentTexts } from '../../domain/consentTexts.ts'
import { fullDay } from '../../domain/dates.ts'
import { queries } from '../../queries/queries.ts'
import { Button, Checkbox, Loaded, problemText, Status } from '../../ui/index.ts'
import { DeleteAccount } from '../settings/DeleteAccount.tsx'
import { ExportData } from '../settings/ExportData.tsx'
import { SignOut } from '../settings/SignOut.tsx'
import '../settings/settings.css'
import { useFocusOnError } from './useFocusOnError.ts'
import './onboarding.css'

/** Agreeing again is a new decision: nothing is ticked in advance. */
function AgreeAgain({ missing }: { missing: readonly ConsentText[] }) {
  const client = useQueryClient()
  const [ticked, setTicked] = useState<readonly string[]>([])
  const [attempt, setAttempt] = useState(0)
  const form = useFocusOnError<HTMLFormElement>(attempt)
  const agree = useMutation({
    mutationFn: async () => {
      for (const { type, version } of missing) await alice.decideConsent({ type, given: true, wordingVersion: version })
    },
    // The gate opens the app as soon as the account is no longer locked.
    onSuccess: () => client.invalidateQueries({ queryKey: queries.me().queryKey }),
    onError: () => client.invalidateQueries({ queryKey: queries.consents().queryKey }),
  })
  const submit = (event: FormEvent) => {
    event.preventDefault()
    if (missing.every((one) => ticked.includes(one.type))) agree.mutate()
    else setAttempt(attempt + 1)
  }
  return (
    <form ref={form} className="stack" onSubmit={submit} noValidate>
      {missing.map(({ type, title, text }) => (
        <Checkbox
          key={type}
          label={title}
          hint={text}
          checked={ticked.includes(type)}
          onChange={(on) => setTicked((before) => (on ? [...before, type] : before.filter((one) => one !== type)))}
          error={attempt > 0 && !ticked.includes(type) ? 'Tick this if you agree.' : null}
        />
      ))}
      {agree.isError ? <Status tone="error">{problemText(agree.error)}</Status> : null}
      <div>
        <Button type="submit" busy={agree.isPending}>
          {agree.isPending ? 'Opening Alice' : 'Agree and carry on'}
        </Button>
      </div>
    </form>
  )
}

const Part = ({ id, title, children }: { id: string; title: string; children: ReactNode }) => (
  <section className="stack" aria-labelledby={id}>
    <h2 id={id}>{title}</h2>
    {children}
  </section>
)

const missingOf = (consents: readonly Consent[]) =>
  consentTexts.filter(({ type, required }) => required && !consents.some((one) => one.type === type && one.given))

function Withdrawn({ me }: { me: Me }) {
  const consents = useQuery(queries.consents())
  return (
    <Page title="Alice is paused">
      <div className="settings">
        <div className="stack">
          <p className="lead">You withdrew your consent, so Alice has stopped using your data.</p>
          <p>
            {me.deletionOn ? `Nothing is lost until ${fullDay(me.deletionOn)}. On that day your account and everything in it is deleted.` : 'Your account and everything in it is deleted 30 days after that.'}{' '}
            Help and SOS, at the top of the page, stay open for you.
          </p>
        </div>
        <Part id="again" title="Would you like to carry on?">
          <p>Agree again, and everything is where you left it.</p>
          <Loaded query={consents}>{(data) => <AgreeAgain missing={missingOf(data.consents)} />}</Loaded>
        </Part>
        <Part id="copy" title="A copy of your data">
          <p>You can still download everything Alice keeps about you.</p>
          <ExportData />
        </Part>
        <Part id="leave" title="Finished here?">
          <p>Sign out, or have your account deleted without waiting to change your mind.</p>
          <SignOut />
          <DeleteAccount />
        </Part>
      </div>
    </Page>
  )
}

const Deleted = ({ me }: { me: Me }) => (
  <Page title="Your account will be deleted">
    <div className="settings">
      <div className="stack">
        <p className="lead">
          {me.deletionOn ? `Everything in it will be gone by ${fullDay(me.deletionOn)}.` : 'Everything in it will be gone within 30 days.'} There’s nothing more you need to do.
        </p>
        <p>
          We’ve also sent this to you by email. If you didn’t ask for it, <Link to="/support">get in touch</Link> straight away. If things feel hard right now, help and SOS at the top of the page
          are still open for you.
        </p>
      </div>
      <Part id="copy" title="A copy of your data">
        <p>Until then you can still download everything Alice keeps about you.</p>
        <ExportData />
      </Part>
      <SignOut />
    </div>
  </Page>
)

/** All that is left while consent is withdrawn or a deletion is on its way (D-33, D-63). */
export function LockedPage() {
  const me = useQuery(queries.me()).data
  if (!me) return null
  return me.lockedBecause === 'deletion' ? <Deleted me={me} /> : <Withdrawn me={me} />
}
