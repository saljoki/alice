import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useRef, useState } from 'react'
import { Link } from 'react-router'
import { alice } from '../../api/alice.ts'
import type { Consent, ConsentDecision } from '../../api/types.ts'
import { Page } from '../../app/Page.tsx'
import type { ConsentText } from '../../domain/content.ts'
import { consentTexts } from '../../domain/consentTexts.ts'
import { dayIn, fullDay } from '../../domain/dates.ts'
import { queries } from '../../queries/queries.ts'
import { Button, Dialog, Loaded, problemText, Status } from '../../ui/index.ts'
import { ExportData } from './ExportData.tsx'
import './settings.css'

type WithdrawProps = { onKeep: () => void; onExport: () => void; onWithdraw: () => void }

/** Says what happens before it happens (D-33). */
const WithdrawDialog = ({ onKeep, onExport, onWithdraw }: WithdrawProps) => (
  <Dialog
    title="Withdraw your consent?"
    onClose={onKeep}
    actions={
      <>
        <Button onClick={onKeep}>Keep things as they are</Button>
        <Button variant="secondary" onClick={onExport}>
          Download my data first
        </Button>
        <Button variant="danger" onClick={onWithdraw}>
          Withdraw my consent
        </Button>
      </>
    }
  >
    <p>Alice can’t work without this one, so this is what happens:</p>
    <ul className="plain-list">
      <li>Alice stops using your data straight away.</li>
      <li>Your plan, check-ins and history close. Help and the SOS breathing exercises stay open.</li>
      <li>For 30 days you can agree again and carry on where you were.</li>
      <li>After that, your account and everything in it is deleted for good.</li>
    </ul>
  </Dialog>
)

type ConsentProps = { text: ConsentText; consent: Consent | undefined; timeZone: string; onExport: () => void }

function ConsentItem({ text: { type, title, text, version, required }, consent, timeZone, onExport }: ConsentProps) {
  const client = useQueryClient()
  const [asking, setAsking] = useState(false)
  const given = consent?.given === true
  const decide = useMutation({
    mutationFn: (decision: ConsentDecision) => alice.decideConsent(decision),
    onSuccess: (consents) => {
      client.setQueryData(queries.consents().queryKey, consents)
      // Withdrawing a required one locks the account. The gate then shows the locked screen.
      if (required) void client.invalidateQueries({ queryKey: queries.me().queryKey })
    },
  })
  const say = (yes: boolean) => decide.mutate({ type, given: yes, wordingVersion: version })
  const decidedOn = consent ? fullDay(dayIn(consent.decidedAt, timeZone)) : null
  return (
    <li className="consent">
      <div className="stack stack-s">
        <h3>{title}</h3>
        <p>{text}</p>
        <p className={`small consent-state${given ? ' consent-given' : ''}`} role="status">
          {given ? `You agreed on ${decidedOn}.` : consent && decidedOn ? `You said no on ${decidedOn}.` : 'You haven’t agreed to this.'}
        </p>
      </div>
      {decide.isError ? <Status tone="error">{problemText(decide.error)}</Status> : null}
      <div>
        <Button variant="secondary" busy={decide.isPending} onClick={() => (given && required ? setAsking(true) : say(!given))}>
          {given ? 'Withdraw' : 'I agree'}
          <span className="visually-hidden"> {title}</span>
        </Button>
      </div>
      {asking ? (
        <WithdrawDialog
          onKeep={() => setAsking(false)}
          onExport={() => {
            setAsking(false)
            onExport()
          }}
          onWithdraw={() => {
            setAsking(false)
            say(false)
          }}
        />
      ) : null}
    </li>
  )
}

export function PrivacyPage() {
  const consents = useQuery(queries.consents())
  const timeZone = useQuery(queries.me()).data?.timeZone ?? 'Europe/London'
  const download = useRef<HTMLDivElement>(null)
  // Once the dialog has closed and given the focus back.
  const goToDownload = () => setTimeout(() => download.current?.querySelector('button')?.focus())
  return (
    <Page title="Privacy and consent">
      <div className="settings">
        <section className="stack" aria-labelledby="consents">
          <h2 id="consents">What you agreed to</h2>
          <p>You can change your mind at any time. For the first two, that means Alice stops: we show you what happens before you decide.</p>
          <Loaded query={consents}>
            {(data) => (
              <ul className="consents">
                {consentTexts.map((text) => (
                  <ConsentItem
                    key={text.type}
                    text={text}
                    consent={data.consents.find((one) => one.type === text.type)}
                    timeZone={timeZone}
                    onExport={goToDownload}
                  />
                ))}
              </ul>
            )}
          </Loaded>
        </section>
        <section className="stack" aria-labelledby="copy">
          <h2 id="copy">A copy of your data</h2>
          <p>
            One file with everything Alice keeps about you: your answers, results, plans, check-ins and activities, each with a short explanation. Some of it
            you won’t have seen in the app before. Keep the file somewhere private.
          </p>
          <ExportData place={download} />
        </section>
        <section className="stack" aria-labelledby="more">
          <h2 id="more">More about your data</h2>
          <ul className="plain-list">
            <li>
              <Link to="/privacy">Read the privacy notice</Link>
            </li>
            <li>
              <Link to="/settings/account">Delete your account</Link>
            </li>
          </ul>
        </section>
      </div>
    </Page>
  )
}
