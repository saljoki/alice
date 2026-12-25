import { type ComponentType, useEffect, useRef, useState } from 'react'
import { ApiProblem } from '../api/client.ts'
import { Failed, Loading } from '../ui/Loaded.tsx'
import { useCovered } from './controls.tsx'
import { Page } from './Page.tsx'
import { startAgainAfterRelease } from './serviceWorker.ts'

/**
 * A screen that loads when it is opened. Its frame is there from the start and stays when loading fails, with help and
 * SOS in it (D-39). `React.lazy` would keep the old screen up without a sign, and remember a failure for good.
 */
export function later<Name extends string>(load: () => Promise<Record<Name, ComponentType>>, name: Name): ComponentType {
  let loaded: ComponentType | null = null
  return function Later() {
    const [Screen, setScreen] = useState(() => loaded)
    const [error, setError] = useState<unknown>(null)
    const [attempt, setAttempt] = useState(1)
    const covered = useCovered()
    const seen = useRef(true)
    useEffect(() => {
      seen.current = !covered
    }, [covered])
    useEffect(() => {
      if (loaded) return
      let left = false
      const open = async () => {
        try {
          loaded = (await load())[name]
          if (!left) setScreen(() => loaded)
        } catch (reason) {
          // Only for someone who is waiting for this screen: anywhere else, a new start would interrupt them.
          const starting = await startAgainAfterRelease(() => !left && seen.current)
          if (!left && !starting) setError(navigator.onLine ? reason : new ApiProblem(0, 'offline'))
        }
      }
      void open()
      return () => {
        left = true
      }
    }, [attempt])

    if (Screen) return <Screen />
    if (error === null) return <Loading />
    return (
      <Page title="This page can’t open just now">
        <Failed
          error={error}
          onRetry={() => {
            setError(null)
            setAttempt(attempt + 1)
          }}
        />
      </Page>
    )
  }
}
