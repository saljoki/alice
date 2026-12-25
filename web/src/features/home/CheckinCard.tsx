import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useCallback, useEffect, useRef, useState } from 'react'
import { alice } from '../../api/alice.ts'
import { hasCode } from '../../api/client.ts'
import type { CheckinDays } from '../../api/types.ts'
import { useShowHelp } from '../../app/controls.tsx'
import { queries } from '../../queries/queries.ts'
import { useText } from '../../queries/useText.ts'
import { Button, Card, DoneIcon, Loaded, Slider, Status } from '../../ui/index.ts'

type Feeling = { stress: number; mood: number }
/** With the moment it was given: it belongs to that day, even when it is sent after midnight. */
type Entry = Feeling & { recordedAt: string }

/** A slider that was let go is probably final. One that only changed may still be moving, or a screen reader moved it. */
const pauseAfter = { letGo: 700, change: 2000 }

/** Saves a moment after the last change, one save after the other, and at once when the user moves on. */
function useSavedCheckin(today: string, onSaved: (sent: Feeling) => void) {
  const client = useQueryClient()
  const showHelp = useShowHelp()
  const waiting = useRef<Entry | null>(null)
  const timer = useRef<ReturnType<typeof setTimeout> | undefined>(undefined)
  const { mutate, ...save } = useMutation({
    scope: { id: 'checkin' },
    mutationFn: (entry: Entry) => alice.saveCheckin(today, entry),
    // An answer that is still on its way is older than this entry.
    onMutate: () => client.cancelQueries({ queryKey: queries.checkins().queryKey }),
    onSuccess: ({ checkin: { date, stress, mood }, safety }, sent) => {
      client.setQueryData<CheckinDays>(queries.checkins().queryKey, (before) =>
        before && { ...before, days: before.days.map((day) => (day.date === date ? { date, checkin: { stress, mood } } : day)) },
      )
      onSaved(sent)
      // Every check-in can bring the help card or take it away.
      void client.invalidateQueries({ queryKey: queries.safetyCard().queryKey })
      if (safety?.display === 'screen') void showHelp()
    },
    onError: (error, entry) => {
      if (!hasCode(error, 'invalid_date')) {
        // Goes out again with "Try again", or when the user moves on.
        if (!hasCode(error, 'signed_out')) waiting.current ??= entry
        return
      }
      // Midnight has passed: ask for the new day, which starts with an empty check-in.
      void client.invalidateQueries({ queryKey: queries.me().queryKey })
      void client.invalidateQueries({ queryKey: queries.checkins().queryKey })
    },
  })
  const saveNow = useCallback(() => {
    clearTimeout(timer.current)
    if (waiting.current) mutate(waiting.current)
    waiting.current = null
  }, [mutate])
  useEffect(() => {
    document.addEventListener('visibilitychange', saveNow)
    return () => {
      document.removeEventListener('visibilitychange', saveNow)
      saveNow()
    }
  }, [saveNow])
  const saveSoon = (feeling: Feeling, pause: number) => {
    // A tap on the exact middle is reported as a change only after the slider was let go. The short wait stands.
    if (waiting.current?.stress === feeling.stress && waiting.current.mood === feeling.mood && pause === pauseAfter.change) return
    waiting.current = { ...feeling, recordedAt: new Date().toISOString() }
    clearTimeout(timer.current)
    timer.current = setTimeout(saveNow, pause)
  }
  const retry = () => {
    // Nothing waits after a refusal because of the time, so that one is stamped anew.
    if (save.variables) waiting.current ??= { ...save.variables, recordedAt: new Date().toISOString() }
    saveNow()
  }
  return { save, saveSoon, retry }
}

function Today({ today, saved }: { today: string; saved: Feeling | null }) {
  const text = useText()
  // Only what isn't saved yet. The rest follows the saved check-in, which can also change in another window.
  const [changedStress, setStress] = useState<number | null>(null)
  const [changedMood, setMood] = useState<number | null>(null)
  const stress = changedStress ?? saved?.stress ?? null
  const mood = changedMood ?? saved?.mood ?? null
  const { save, saveSoon, retry } = useSavedCheckin(today, (sent) => {
    setStress((now) => (now === sent.stress ? null : now))
    setMood((now) => (now === sent.mood ? null : now))
  })
  const changed = (next: { stress: number | null; mood: number | null }, pause: number) => {
    if (next.stress === null || next.mood === null) return
    if (pause === pauseAfter.letGo && next.stress === saved?.stress && next.mood === saved.mood && !save.isError) return
    saveSoon({ stress: next.stress, mood: next.mood }, pause)
  }
  return (
    <>
      <Slider
        label="Stress"
        minLabel="None at all"
        maxLabel="As much as it gets"
        value={stress}
        onChange={(value) => {
          setStress(value)
          changed({ stress: value, mood }, pauseAfter.change)
        }}
        onSettled={(value) => changed({ stress: value, mood }, pauseAfter.letGo)}
      />
      <Slider
        label="Mood"
        minLabel="Very low"
        maxLabel="Very good"
        value={mood}
        onChange={(value) => {
          setMood(value)
          changed({ stress, mood: value }, pauseAfter.change)
        }}
        onSettled={(value) => changed({ stress, mood: value }, pauseAfter.letGo)}
      />
      {save.isError ? (
        <Status tone="error">
          <p>
            {hasCode(save.error, 'invalid_date')
              ? 'This isn’t saved yet, because the date or time on this device seems to be wrong. Put it right, then try again.'
              : 'This isn’t saved yet. Check your connection, then try again.'}
          </p>
          <div>
            <Button variant="secondary" onClick={retry}>
              Try again
            </Button>
          </div>
        </Status>
      ) : (
        <p className="checkin-state small soft" role="status">
          {save.isPending ? (
            'Saving'
          ) : saved ? (
            <>
              <DoneIcon size={20} />
              <span>{text('checkin.done')} You can change this until midnight.</span>
            </>
          ) : (
            'Tap each line where it feels right. It saves itself.'
          )}
        </p>
      )}
    </>
  )
}

export function CheckinCard() {
  // Saving sends both feelings, so the one that isn't touched has to be right when the user comes back to this window.
  const checkins = useQuery({ ...queries.checkins(), refetchOnWindowFocus: 'always' })
  return (
    <Card labelledBy="checkin">
      <h2 id="checkin">How is today?</h2>
      <Loaded query={checkins}>
        {({ today, days }) => <Today key={today} today={today} saved={days.find((day) => day.date === today)?.checkin ?? null} />}
      </Loaded>
    </Card>
  )
}
