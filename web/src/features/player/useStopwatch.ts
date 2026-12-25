import { useCallback, useEffect, useRef, useState } from 'react'

export type Stopwatch = {
  /** Whole time so far without the pauses, in milliseconds. Changes a few times a second. */
  elapsed: number
  /** The exact time at this moment, for drawing. */
  read: () => number
}

/** Counts by the clock and not by ticks, so it stays right while the browser is in the background. */
export function useStopwatch(running: boolean): Stopwatch {
  const kept = useRef(0)
  const since = useRef<number | null>(null)
  const [elapsed, setElapsed] = useState(0)
  const read = useCallback(() => kept.current + (since.current === null ? 0 : Math.max(0, Date.now() - since.current)), [])
  useEffect(() => {
    if (!running) return
    since.current = Date.now()
    const timer = setInterval(() => setElapsed(read()), 200)
    return () => {
      clearInterval(timer)
      kept.current = read()
      since.current = null
      setElapsed(kept.current)
    }
  }, [running, read])
  return { elapsed, read }
}
