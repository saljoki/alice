import { useMutation, useQuery } from '@tanstack/react-query'
import { type RefObject, useRef } from 'react'
import { alice } from '../../api/alice.ts'
import { hasCode } from '../../api/client.ts'
import { saveFile } from '../../domain/saveFile.ts'
import { queries } from '../../queries/queries.ts'
import { Button, problemText, Status } from '../../ui/index.ts'
import { ConfirmItsYou, useFocusAfterwards } from './ConfirmItsYou.tsx'

/** A copy of everything (D-64). Also there while the account is locked. */
export function ExportData({ place: given }: { place?: RefObject<HTMLDivElement | null> }) {
  const own = useRef<HTMLDivElement>(null)
  const place = given ?? own
  const today = useQuery(queries.me()).data?.today
  const load = useMutation({
    mutationFn: alice.exportMyData,
    onSuccess: (file) => saveFile(file, `alice-data-${today ?? 'copy'}.json`),
  })
  const confirming = hasCode(load.error, 'fresh_sign_in_required')
  useFocusAfterwards(confirming, place)
  if (confirming) {
    return (
      <ConfirmItsYou
        button="Download my data"
        why="Your data is private, so we check before we hand it out."
        then="The download starts as soon as you enter the code."
        onConfirmed={() => load.mutate()}
        onCancel={() => load.reset()}
      />
    )
  }
  return (
    <div className="stack">
      {load.isSuccess ? (
        <Status tone="success">
          <p>Your data is in your downloads.</p>
        </Status>
      ) : null}
      {load.isError ? <Status tone="error">{problemText(load.error)}</Status> : null}
      <div ref={place}>
        <Button variant="secondary" busy={load.isPending} onClick={() => load.mutate()}>
          {load.isPending ? 'Collecting your data' : 'Download my data'}
        </Button>
      </div>
    </div>
  )
}
