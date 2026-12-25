import { useMutation, useQueryClient } from '@tanstack/react-query'
import { alice } from '../../api/alice.ts'
import { startSession } from '../../queries/queries.ts'
import { Button, problemText, Status } from '../../ui/index.ts'

export function SignOut() {
  const client = useQueryClient()
  const leave = useMutation({ mutationFn: alice.signOut, onSuccess: () => startSession(client, { signedIn: false }) })
  return (
    <div className="stack">
      {leave.isError ? <Status tone="error">{problemText(leave.error)}</Status> : null}
      <div>
        <Button variant="secondary" busy={leave.isPending} onClick={() => leave.mutate()}>
          {leave.isPending ? 'Signing out' : 'Sign out'}
        </Button>
      </div>
    </div>
  )
}
