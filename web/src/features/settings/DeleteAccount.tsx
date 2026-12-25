import { useMutation, useQueryClient } from '@tanstack/react-query'
import { useRef, useState } from 'react'
import { alice } from '../../api/alice.ts'
import { hasCode } from '../../api/client.ts'
import type { Me } from '../../api/types.ts'
import { queries } from '../../queries/queries.ts'
import { Button, Dialog, problemText, Status } from '../../ui/index.ts'
import { ConfirmItsYou, useFocusAfterwards } from './ConfirmItsYou.tsx'

/** Afterwards the gate shows the locked screen with the date. */
export function DeleteAccount() {
  const client = useQueryClient()
  const [asking, setAsking] = useState(false)
  const place = useRef<HTMLDivElement>(null)
  const remove = useMutation({
    mutationFn: alice.deleteAccount,
    onSuccess: ({ deletionOn }) => {
      client.setQueryData<Me>(queries.me().queryKey, (me) => me && { ...me, access: 'locked', lockedBecause: 'deletion', deletionOn })
      void client.invalidateQueries({ queryKey: queries.me().queryKey })
    },
  })
  const confirming = hasCode(remove.error, 'fresh_sign_in_required')
  useFocusAfterwards(confirming, place)
  if (confirming) {
    return (
      <ConfirmItsYou
        button="Delete my account"
        why="Nobody else should be able to delete your account, so we check first."
        then="Your account closes as soon as you enter the code."
        onConfirmed={() => remove.mutate()}
        onCancel={() => remove.reset()}
      />
    )
  }
  return (
    <div className="stack">
      {remove.isError ? <Status tone="error">{problemText(remove.error)}</Status> : null}
      <div ref={place}>
        <Button variant="danger" busy={remove.isPending} onClick={() => setAsking(true)}>
          {remove.isPending ? 'One moment' : 'Delete my account'}
        </Button>
      </div>
      {asking ? (
        <Dialog
          title="Delete your account?"
          onClose={() => setAsking(false)}
          actions={
            <>
              <Button onClick={() => setAsking(false)}>Keep my account</Button>
              <Button
                variant="danger"
                onClick={() => {
                  setAsking(false)
                  remove.mutate()
                }}
              >
                Delete my account
              </Button>
            </>
          }
        >
          <p>Your account closes straight away. Everything in it is deleted within 30 days, and we show you the date.</p>
          <p>This can’t be undone. If you want to keep a copy of your data, download it first.</p>
        </Dialog>
      ) : null}
    </div>
  )
}
