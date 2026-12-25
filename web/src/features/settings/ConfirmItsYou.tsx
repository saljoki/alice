import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { type RefObject, useEffect, useRef, useState } from 'react'
import { alice } from '../../api/alice.ts'
import { focusHeading } from '../../app/focusHeading.ts'
import { queries, tellOtherTabs } from '../../queries/queries.ts'
import { Button, Loaded, problemText, Status } from '../../ui/index.ts'
import { EmailForm, SignInCodeForm } from '../onboarding/EmailCode.tsx'

type Props = {
  why: string
  /** What the right code sets off, so that nobody enters it unawares. */
  then: string
  /** The words on the button that led here. */
  button: string
  onConfirmed: () => void
  onCancel: () => void
}

function SendCode({ email, why, then, onConfirmed, onCancel, onSent }: Props & { email: string; onSent: () => void }) {
  const [sent, setSent] = useState(false)
  const send = useMutation({
    mutationFn: () => alice.requestCode(email),
    onSuccess: () => {
      setSent(true)
      onSent()
    },
  })
  const cancel = (
    <Button variant="quiet" onClick={onCancel}>
      Not now
    </Button>
  )
  if (sent) {
    return (
      <>
        <p>{then}</p>
        <SignInCodeForm email={email} onVerified={onConfirmed} />
        <div>{cancel}</div>
      </>
    )
  }
  return (
    <>
      <p>
        {why} We’ll send a code to <strong className="address">{email}</strong>.
      </p>
      {send.isError ? <Status tone="error">{problemText(send.error)}</Status> : null}
      <div className="row">
        <Button busy={send.isPending} onClick={() => send.mutate()}>
          {send.isPending ? 'Sending' : 'Send me a code'}
        </Button>
        {cancel}
      </div>
    </>
  )
}

/**
 * A locked account doesn't tell its address, so the user types it. It could belong to another account, so this is a
 * full sign-in, and nothing goes on by itself afterwards.
 */
function SignInAgain({ button, onStep, onCancel }: { button: string; onStep: () => void; onCancel: () => void }) {
  const client = useQueryClient()
  const [email, setEmail] = useState<string | null>(null)
  const [unknown, setUnknown] = useState(false)
  if (email !== null) {
    return (
      <SignInCodeForm
        email={email}
        onOtherAddress={() => setEmail(null)}
        onVerified={(result) => {
          if (result.status === 'signed_in') {
            onCancel()
            tellOtherTabs(true)
            // Someone was signed in before too, so the session itself doesn't change and nothing would load anew.
            void client.resetQueries({ predicate: ({ queryKey }) => queryKey[0] !== 'session' }).then(focusHeading)
            return
          }
          setUnknown(true)
          setEmail(null)
          onStep()
        }}
      />
    )
  }
  return (
    <>
      <p>Your data is private, so please sign in once more. After that, choose “{button}” again.</p>
      {unknown ? <Status tone="error">There’s no account with that address. Try the one you joined with.</Status> : null}
      <EmailForm
        hint="The one you use for Alice. We’ll send you a code."
        onSent={(address) => {
          setEmail(address)
          onStep()
        }}
      />
      <div>
        <Button variant="quiet" onClick={onCancel}>
          Not now
        </Button>
      </div>
    </>
  )
}

/** {@link ConfirmItsYou} takes the place of a button. When it goes, the focus goes back there. */
export function useFocusAfterwards(confirming: boolean, place: RefObject<HTMLElement | null>): void {
  const before = useRef(false)
  useEffect(() => {
    if (before.current && !confirming) place.current?.querySelector('button')?.focus()
    before.current = confirming
  }, [confirming, place])
}

/** The backend wants a sign-in from the last few minutes before it hands out or deletes everything. */
export function ConfirmItsYou(props: Props) {
  const locked = useQuery(queries.me()).data?.access === 'locked'
  // Not asked for while locked: the refusal would come back each time the user returns from their mailbox. The address
  // can still be here from before a withdrawal.
  const identity = useQuery({ ...queries.identity(), enabled: !locked })
  const heading = useRef<HTMLHeadingElement>(null)
  const focus = () => heading.current?.focus()
  useEffect(focus, [])
  return (
    <div className="stack confirm">
      <h3 ref={heading} tabIndex={-1}>
        First, let’s check it’s you
      </h3>
      {locked && identity.data === undefined ? (
        <SignInAgain button={props.button} onStep={focus} onCancel={props.onCancel} />
      ) : (
        <Loaded query={identity}>{({ email }) => <SendCode {...props} email={email} onSent={focus} />}</Loaded>
      )}
    </div>
  )
}
