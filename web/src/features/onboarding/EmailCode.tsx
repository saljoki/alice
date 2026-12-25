import { useMutation } from '@tanstack/react-query'
import { type FormEvent, useState } from 'react'
import { alice } from '../../api/alice.ts'
import { ApiProblem, hasCode } from '../../api/client.ts'
import type { VerifyResult } from '../../api/types.ts'
import { Button, problemText, Status, TextField } from '../../ui/index.ts'
import { useFocusOnError } from './useFocusOnError.ts'

const looksLikeEmail = (text: string) => /^\S+@\S+\.\S+$/.test(text)

const sendProblem = (error: unknown): string =>
  hasCode(error, 'offline', 'too_many_requests')
    ? problemText(error)
    : 'We couldn’t send the email just now. Try again in a moment.'

type EmailFormProps = {
  label?: string
  startWith?: string | undefined
  hint: string
  /** Asks for the code. By default a code to sign in with. */
  send?: (email: string) => Promise<void>
  /** Just before an address leaves the browser. */
  onSend?: (email: string) => void
  onSent: (email: string) => void
}

export function EmailForm({ label = 'Email address', startWith = '', hint, send: request = alice.requestCode, onSend, onSent }: EmailFormProps) {
  const [email, setEmail] = useState(startWith)
  const [attempt, setAttempt] = useState(0)
  const [problem, setProblem] = useState<string | null>(null)
  const form = useFocusOnError<HTMLFormElement>(attempt)
  const wrongAddress = 'Enter an email address like name@example.com.'
  const send = useMutation({
    mutationFn: (address: string) => request(address),
    onSuccess: (_, address) => onSent(address),
    onError: (error) => {
      if (!(error instanceof ApiProblem && error.status === 400)) return
      setProblem(wrongAddress)
      setAttempt((before) => before + 1)
    },
  })
  const submit = (event: FormEvent) => {
    event.preventDefault()
    if (send.isPending) return
    const address = email.trim()
    if (looksLikeEmail(address)) {
      setProblem(null)
      onSend?.(address)
      send.mutate(address)
    } else {
      setProblem(wrongAddress)
      setAttempt(attempt + 1)
    }
  }
  return (
    <form ref={form} className="form-stack" onSubmit={submit} noValidate>
      <TextField
        label={label}
        hint={hint}
        error={problem}
        type="email"
        autoComplete="email"
        autoCapitalize="none"
        spellCheck={false}
        maxLength={300}
        value={email}
        onChange={(event) => setEmail(event.target.value)}
      />
      {send.isError && !problem ? <Status tone="error">{sendProblem(send.error)}</Status> : null}
      <div>
        <Button type="submit" busy={send.isPending}>
          {send.isPending ? 'Sending' : 'Send me a code'}
        </Button>
      </div>
    </form>
  )
}

const codeLength = 6

type CodeFormProps<R> = {
  email: string
  verify: (code: string) => Promise<R>
  onVerified: (result: R) => void
  send?: (email: string) => Promise<void>
  /** Left out where the address is fixed. */
  onOtherAddress?: () => void
  /** The words for a refusal that only this use of the form knows. */
  refusal?: (error: unknown) => string | null
}

/** For a code to sign in with. */
export const SignInCodeForm = (props: Omit<CodeFormProps<VerifyResult>, 'verify'>) => (
  <CodeForm {...props} verify={(code) => alice.verifyCode(props.email, code)} />
)

export function CodeForm<R>({ email, verify: confirm, onVerified, send = alice.requestCode, onOtherAddress, refusal }: CodeFormProps<R>) {
  const [code, setCode] = useState('')
  const [problem, setProblem] = useState<string | null>(null)
  const [attempt, setAttempt] = useState(0)
  const form = useFocusOnError<HTMLFormElement>(attempt)
  const refuse = (text: string) => {
    setProblem(text)
    setAttempt((before) => before + 1)
  }
  const verify = useMutation({
    mutationFn: (entered: string) => confirm(entered),
    onSuccess: onVerified,
    onError: (error) => {
      const words = refusal?.(error)
      if (words) refuse(words)
      else if (hasCode(error, 'invalid_code')) refuse('That code doesn’t match, or it has run out. Check it, or ask for a new one.')
    },
  })
  const again = useMutation({
    mutationFn: () => send(email),
    onSuccess: () => {
      setCode('')
      setProblem(null)
      verify.reset()
    },
  })
  const check = (entered: string) => {
    if (verify.isPending) return
    if (entered.length === codeLength) {
      setProblem(null)
      verify.mutate(entered)
    } else {
      refuse('Enter all 6 digits of the code.')
    }
  }
  const change = (text: string) => {
    const digits = text.replace(/\D/g, '').slice(0, codeLength)
    setCode(digits)
    // Typing or pasting the last digit is enough.
    if (digits.length === codeLength && digits !== code) check(digits)
  }
  return (
    <div className="form-stack">
      <p>
        We sent a 6-digit code to <strong className="address">{email}</strong>. It works for 10 minutes.
      </p>
      <form
        ref={form}
        className="form-stack"
        noValidate
        onSubmit={(event) => {
          event.preventDefault()
          check(code)
        }}
      >
        <TextField
          label="Code"
          error={problem}
          width="code"
          inputMode="numeric"
          autoComplete="one-time-code"
          value={code}
          onChange={(event) => change(event.target.value)}
        />
        {verify.isError && !problem ? <Status tone="error">{problemText(verify.error)}</Status> : null}
        <div>
          <Button type="submit" busy={verify.isPending}>
            {verify.isPending ? 'Checking' : 'Continue'}
          </Button>
        </div>
      </form>
      <div className="stack stack-s">
        <h2 className="quiet-title">No email yet?</h2>
        <p className="soft">It can take a minute. Have a look in your junk folder too.</p>
        <div className="row">
          <Button variant="quiet" busy={again.isPending} onClick={() => again.mutate()}>
            Send a new code
          </Button>
          {onOtherAddress ? (
            <Button variant="quiet" onClick={onOtherAddress}>
              Use another address
            </Button>
          ) : null}
        </div>
        {again.isSuccess ? <Status tone="success">A new code is on its way. Only the newest one works.</Status> : null}
        {again.isError ? <Status tone="error">{sendProblem(again.error)}</Status> : null}
      </div>
    </div>
  )
}
