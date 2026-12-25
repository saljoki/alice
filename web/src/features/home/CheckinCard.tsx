import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { type RefObject, useCallback, useEffect, useMemo, useRef, useState } from 'react'
import { alice } from '../../api/alice.ts'
import { hasCode } from '../../api/client.ts'
import type { CheckinDays, CheckinInput } from '../../api/types.ts'
import { useShowHelp } from '../../app/controls.tsx'
import { queries } from '../../queries/queries.ts'
import { useText } from '../../queries/useText.ts'
import { Button, Card, DoneIcon, Loaded, Slider, Status } from '../../ui/index.ts'

type Feeling = { stress: number; mood: number }

/** A slider that was let go is probably final. One that only changed may still be moving, or a screen reader moved it. */
const pauseAfter = { letGo: 700, change: 2000 }

/** Saves a moment after the last change, one save after the other, and at once when the user moves on. */
function useSavedCheckin(today: string, onSaved: (sent: Feeling) => void) {
  const client = useQueryClient()
  const showHelp = useShowHelp()
  const unsent = useMemo(() => queries.unsentCheckin(today).queryKey, [today])
  const sending = useRef<string | null>(null)
  const timer = useRef<ReturnType<typeof setTimeout> | undefined>(undefined)
  /** Unless another one was given since: that one is still to come. */
  const forget = (entry: CheckinInput) => {
    if (client.getQueryData(unsent)?.recordedAt === entry.recordedAt) client.removeQueries({ queryKey: unsent })
  }
  const { mutate, ...save } = useMutation({
    scope: { id: 'checkin' },
    mutationFn: (entry: CheckinInput) => alice.saveCheckin(today, entry),
    // An answer that is still on its way is older than this entry.
    onMutate: () => client.cancelQueries({ queryKey: queries.checkins().queryKey }),
    onSuccess: ({ checkin: { date, stress, mood }, safety }, sent) => {
      client.setQueryData<CheckinDays>(queries.checkins().queryKey, (before) =>
        before && { ...before, days: before.days.map((day) => (day.date === date ? { date, checkin: { stress, mood } } : day)) },
      )
      // A read that began in the meantime can still be older than this save.
      if (client.isFetching({ queryKey: queries.checkins().queryKey }) > 0) void client.invalidateQueries({ queryKey: queries.checkins().queryKey })
      forget(sent)
      onSaved(sent)
      // Every check-in can bring the help card or take it away.
      void client.invalidateQueries({ queryKey: queries.safetyCard().queryKey })
      if (safety?.display === 'screen') void showHelp()
    },
    onError: (error, entry) => {
      // Goes out again with "Try again", when the user moves on and when Home opens again.
      if (sending.current === entry.recordedAt) sending.current = null
      if (hasCode(error, 'signed_out', 'invalid_date')) forget(entry)
      if (!hasCode(error, 'invalid_date')) return
      // Midnight has passed: ask for the new day, which starts with an empty check-in.
      void client.invalidateQueries({ queryKey: queries.me().queryKey })
      void client.invalidateQueries({ queryKey: queries.checkins().queryKey })
    },
  })
  const saveNow = useCallback(() => {
    clearTimeout(timer.current)
    const entry = client.getQueryData(unsent)
    if (!entry || entry.recordedAt === sending.current) return
    sending.current = entry.recordedAt
    mutate(entry)
  }, [client, mutate, unsent])
  useEffect(() => {
    // Left from the last time Home was open.
    saveNow()
    document.addEventListener('visibilitychange', saveNow)
    return () => {
      document.removeEventListener('visibilitychange', saveNow)
      saveNow()
    }
  }, [saveNow])
  const saveSoon = useCallback(
    (feeling: Feeling, pause: number) => {
      // A tap on the exact middle is reported as a change only after the slider was let go. The short wait stands.
      const entry = client.getQueryData(unsent)
      if (entry?.stress === feeling.stress && entry.mood === feeling.mood && pause === pauseAfter.change) return
      client.setQueryData(unsent, { ...feeling, recordedAt: new Date().toISOString() })
      clearTimeout(timer.current)
      timer.current = setTimeout(saveNow, pause)
    },
    [client, saveNow, unsent],
  )
  const retry = () => {
    // Nothing waits after a refusal because of the time, so that one is stamped anew.
    if (save.variables) client.setQueryData(unsent, (entry) => entry ?? { ...save.variables, recordedAt: new Date().toISOString() })
    saveNow()
  }
  return { save, saveSoon, retry }
}

type TodayProps = { today: string; saved: Feeling | null; heading: RefObject<HTMLHeadingElement | null> }

function Today({ today, saved, heading }: TodayProps) {
  const text = useText()
  const client = useQueryClient()
  const [unsent] = useState(() => client.getQueryData(queries.unsentCheckin(today).queryKey))
  // Only what isn't saved yet. The rest follows the saved check-in, which can also change in another window.
  const [changedStress, setStress] = useState<number | null>(unsent?.stress ?? null)
  const [changedMood, setMood] = useState<number | null>(unsent?.mood ?? null)
  const stress = changedStress ?? saved?.stress ?? null
  const mood = changedMood ?? saved?.mood ?? null
  const { save, saveSoon, retry } = useSavedCheckin(today, (sent) => {
    setStress((now) => (now === sent.stress ? null : now))
    setMood((now) => (now === sent.mood ? null : now))
  })
  const complete = stress !== null && mood !== null
  const isSaved = saved !== null && stress === saved.stress && mood === saved.mood
  // Half an answer can become a whole one without a touch, when the other half was saved in another window.
  useEffect(() => {
    if (!complete || isSaved || client.getQueryData(queries.unsentCheckin(today).queryKey)) return
    saveSoon({ stress, mood }, pauseAfter.letGo)
  }, [client, complete, isSaved, mood, saveSoon, stress, today])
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
            <Button
              variant="secondary"
              onClick={() => {
                // The button goes as soon as it is pressed.
                heading.current?.focus()
                retry()
              }}
            >
              Try again
            </Button>
          </div>
        </Status>
      ) : (
        <p className="checkin-state small soft" role="status">
          {isSaved && !save.isPending ? (
            <>
              <DoneIcon size={20} />
              <span>{text('checkin.done')} You can change this until midnight.</span>
            </>
          ) : complete ? (
            'Saving'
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
  const heading = useRef<HTMLHeadingElement>(null)
  return (
    <Card labelledBy="checkin">
      <h2 id="checkin" ref={heading} tabIndex={-1}>
        How is today?
      </h2>
      <Loaded query={checkins}>
        {({ today, days }) => (
          <Today key={today} today={today} saved={days.find((day) => day.date === today)?.checkin ?? null} heading={heading} />
        )}
      </Loaded>
    </Card>
  )
}
