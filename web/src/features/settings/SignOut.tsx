import { useMutation, useQueryClient } from '@tanstack/react-query'
import { alice } from '../../api/alice.ts'
import { startSession } from '../../queries/queries.ts'
import { Button, problemText, Status } from '../../ui/index.ts'

/** On this device, or on every one of them, for example after losing a phone. */
export function SignOut({ everywhere = false }: { everywhere?: boolean }) {
  const client = useQueryClient()
  const leave = useMutation({
    mutationFn: everywhere ? alice.signOutEverywhere : alice.signOut,
    onSuccess: () => startSession(client, { signedIn: false }),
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
