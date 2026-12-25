import { useEffect, useRef } from 'react'

/**
 * Calls `send` when someone leaves the screen while `waiting` is true, so that a session they finished counts even if
 * they never press the button on its last screen.
 */
export function useUnsent(waiting: boolean, send: () => void): void {
  const latest = useRef({ waiting, send })
  const here = useRef(false)
  useEffect(() => {
    latest.current = { waiting, send }
  })
  useEffect(() => {
    here.current = true
    const leave = () => {
      if (latest.current.waiting) latest.current.send()
    }
    window.addEventListener('pagehide', leave)
    return () => {
      here.current = false
      window.removeEventListener('pagehide', leave)
      // In development React takes a screen away and puts it back at once. That isn't leaving.
      setTimeout(() => {
        if (!here.current) leave()
      })
    }
  }, [])
}
