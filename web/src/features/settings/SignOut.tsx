import { useMutation, useQueryClient } from '@tanstack/react-query'
import { useNavigate } from 'react-router'
import { alice } from '../../api/alice.ts'
import { hasCode } from '../../api/client.ts'
import { moveOn } from '../../app/controls.tsx'
import { startSession } from '../../queries/queries.ts'
import { Button, problemText, Status } from '../../ui/index.ts'
import type { SignInState } from '../onboarding/SignInPage.tsx'

/** On this device, or on every one of them, for example after losing a phone. */
export function SignOut({ everywhere = false }: { everywhere?: boolean }) {
  const client = useQueryClient()
  const navigate = useNavigate()
  const leave = useMutation({
    mutationFn: everywhere ? alice.signOutEverywhere : alice.signOut,
    onSuccess: () => startSession(client, { signedIn: false }),
    onError: (error) => {
      // This device was signed out before, so nobody knows whether the others are. Only the user can make sure.
      if (!everywhere || !hasCode(error, 'signed_out')) return
      // At once, or the gate would send them to the welcome page first.
      void moveOn(() => navigate('/sign-in', { state: { devicesLeft: true } satisfies SignInState, flushSync: true }))
    },
  })
  return (
    <div className="stack">
      {leave.isError ? <Status tone="error">{problemText(leave.error)}</Status> : null}
      <div>
        <Button variant="secondary" busy={leave.isPending} onClick={() => leave.mutate()}>
          {leave.isPending ? 'Signing out' : everywhere ? 'Sign out on all devices' : 'Sign out'}
        </Button>
      </div>
    </div>
  )
}
