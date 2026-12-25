import { useQuery } from '@tanstack/react-query'
import { useCallback, useEffect, useState } from 'react'
import { useBlocker } from 'react-router'
import { type Entry, hasWords, journalText } from '../../domain/journal.ts'
import { isOpenToAll } from '../../domain/standing.ts'
import { queries } from '../../queries/queries.ts'
import { Button, Dialog, Status, TextArea } from '../../ui/index.ts'

export type Journal = { entries: Entry[]; write: (index: number, text: string) => void; text: string; kept: boolean; markKept: () => void }

/** The words live in this component's memory and nowhere else: not in storage, not in a request (D-23, W-1). */
export function useJournal(title: string, prompts: readonly string[]): Journal {
  const today = useQuery(queries.me()).data?.today
  const [entries, setEntries] = useState<Entry[]>(() => (prompts.length > 0 ? prompts : ['Your notes']).map((prompt) => ({ prompt, text: '' })))
  const [keptText, setKeptText] = useState<string | null>(null)
  const text = journalText(title, today, entries)
  return {
    entries,
    write: useCallback((index, words) => setEntries((all) => all.map((one, at) => (at === index ? { ...one, text: words } : one))), []),
    text,
    kept: !hasWords(entries) || keptText === text,
    markKept: () => setKeptText(text),
  }
}

export const JournalFields = ({ journal }: { journal: Journal }) => (
  <div className="stack stack-l">
    {journal.entries.map((entry, index) => (
      <TextArea key={entry.prompt} label={entry.prompt} value={entry.text} rows={5} autoComplete="off" onChange={(event) => journal.write(index, event.target.value)} />
    ))}
  </div>
)

/** Copy and download: the only two ways to keep what was written. */
export function KeepWords({ journal, name }: { journal: Journal; name: string }) {
  const [told, setTold] = useState<{ tone: 'success' | 'error'; text: string } | null>(null)
  if (!hasWords(journal.entries)) return null

  const copy = async () => {
    try {
      await navigator.clipboard.writeText(journal.text)
      journal.markKept()
      setTold({ tone: 'success', text: 'Copied. Paste it somewhere only you can see.' })
    } catch {
      setTold({ tone: 'error', text: 'Your browser didn’t allow copying. Try the download instead.' })
    }
  }
  const download = () => {
    const url = URL.createObjectURL(new Blob([journal.text], { type: 'text/plain;charset=utf-8' }))
    const link = document.createElement('a')
    link.href = url
    link.download = `${name.toLowerCase().replaceAll(/[^a-z0-9]+/g, '-')}.txt`
    link.click()
    setTimeout(() => URL.revokeObjectURL(url), 10_000)
    journal.markKept()
    setTold({ tone: 'success', text: 'Saved to your downloads. Anyone who uses this device can open it there.' })
  }
  return (
    <div className="stack">
      <p>Alice doesn’t save or send what you write. If you want to keep it, copy or download it before you leave this page.</p>
      <div className="row">
        <Button variant="secondary" onClick={() => void copy()}>
          Copy
        </Button>
        <Button variant="secondary" onClick={download}>
          Download
        </Button>
      </div>
      {told && (journal.kept || told.tone === 'error') ? (
        <Status tone={told.tone}>
          <p>{told.text}</p>
        </Status>
      ) : null}
    </div>
  )
}

/** Asks before words get lost. Help and SOS open on top of the page, so they never ask. */
export function LeaveGuard({ journal }: { journal: Journal }) {
  const losing = !journal.kept
  const blocker = useBlocker(({ currentLocation, nextLocation }) => {
    const [from, to] = [currentLocation.pathname, nextLocation.pathname]
    return losing && from !== to && !isOpenToAll(from) && !isOpenToAll(to)
  })
  useEffect(() => {
    if (!losing) return
    const ask = (event: BeforeUnloadEvent) => event.preventDefault()
    window.addEventListener('beforeunload', ask)
    return () => window.removeEventListener('beforeunload', ask)
  }, [losing])
  if (blocker.state !== 'blocked') return null
  return (
    <Dialog
      title="Leave without your words?"
      onClose={blocker.reset}
      actions={
        <>
          <Button onClick={blocker.reset}>Stay here</Button>
          <Button variant="secondary" onClick={blocker.proceed}>
            Leave
          </Button>
        </>
      }
    >
      <p>What you wrote isn’t saved anywhere. If you leave now, it’s gone. To keep it, stay and choose Copy or Download.</p>
    </Dialog>
  )
}
