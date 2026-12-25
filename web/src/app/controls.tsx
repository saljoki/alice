import { createContext, type ReactNode, type RefObject, use, useEffect } from 'react'
import { Link, type Location, Navigate, useLocation, useNavigate } from 'react-router'
import { isOpenToAll } from '../domain/standing.ts'
import { HelpIcon } from '../ui/icons.tsx'

type Below = { pathname: string; search: string; hash: string; state: unknown; key: string }

/** Help and SOS open on top of the current screen, which keeps its state. Closing returns to it. */
export type OverlayState = {
  background?: Below
  /** A safety check opened help, not the user. It is already logged, and the button says Continue (D-35). */
  notice?: boolean
}

/** The path a control was pressed on, seen through an open overlay. */
export const useScreenBelow = (): string => {
  const location = useLocation()
  return (location.state as OverlayState | null)?.background?.pathname ?? location.pathname
}

/** Where the user is at this moment. A screen that they have left only knows where they were. */
export const CurrentLocation = createContext<RefObject<Location | null>>({ current: null })

/** The screen that help or SOS would lie on. When one of them is open already, it's the one below. */
const belowOf = (location: Location): Below | undefined =>
  isOpenToAll(location.pathname) ? (location.state as OverlayState | null)?.background : { ...location }

let waiting: (() => unknown) | null = null

/**
 * Moves on because an answer has arrived, for example after saving. A new address closes help and SOS, so while one of
 * them is open, this waits until the user has closed it.
 */
export function moveOn(go: () => void | Promise<void>): void | Promise<void> {
  if (!isOpenToAll(window.location.pathname)) return go()
  waiting = go
}

/** Lives in the app itself, because the screen that wanted to move on can be gone by then. */
export function useMoveOnLater(covered: boolean): void {
  useEffect(() => {
    if (covered) return
    waiting?.()
    waiting = null
  }, [covered])
}

/**
 * Shows the help screen because the backend answered with a safety notice whose display is `screen`. The answer can
 * come after the user has moved on, so help opens over the screen they are on by then.
 * `over` is the path to continue on, when that isn't the current one.
 */
export function useShowHelp(): (options?: { over?: string }) => Promise<void> {
  const navigate = useNavigate()
  const current = use(CurrentLocation)
  return async ({ over } = {}) => {
    const covered = isOpenToAll(window.location.pathname)
    if (over) await moveOn(() => navigate(over, { replace: true }))
    // They were quicker and opened it themselves. A second one on top would need a second press to close.
    if (window.location.pathname === '/help') return
    const background = over && !covered ? { pathname: over, search: '', hash: '', state: null, key: 'default' } : current.current && belowOf(current.current)
    await navigate('/help', { state: { ...(background ? { background } : {}), notice: true } satisfies OverlayState, preventScrollReset: true })
  }
}

export function OverlayLink({ to, className, children }: { to: '/help' | '/sos'; className: string; children: ReactNode }) {
  const location = useLocation()
  const background = belowOf(location)
  return (
    <Link
      to={to}
      state={background ? ({ background } satisfies OverlayState) : null}
      replace={isOpenToAll(location.pathname)}
      preventScrollReset
      onClick={(event) => {
        // The second of two quick presses can come before this screen knows that the first one has worked.
        if (!isOpenToAll(location.pathname) && isOpenToAll(window.location.pathname)) event.preventDefault()
      }}
      className={className}
    >
      {children}
    </Link>
  )
}

/** On every screen (S4, D-39). Its words and its place never change. */
export const HelpControl = () => (
  <OverlayLink to="/help" className="help-control">
    <HelpIcon size={18} />I need more help
  </OverlayLink>
)

export const SosControl = () => (
  <OverlayLink to="/sos" className="sos-control">
    SOS<span className="visually-hidden"> breathing exercises</span>
  </OverlayLink>
)

/**
 * A press on help or SOS counts, even if a new screen replaces the button before the finger is lifted, for example when
 * loading ends just then. With a mouse, the browser itself drops such a press.
 */
export function useKeepPresses(): void {
  useEffect(() => {
    let pressed: Element | null = null
    let countedAt = -Infinity
    const press = ({ target }: Event) => {
      pressed = target instanceof Element ? target.closest('.help-control, .sos-control') : null
      countedAt = -Infinity
    }
    const release = ({ timeStamp }: Event) => {
      if (!pressed || pressed.isConnected) return
      // The one that is on the screen, or it couldn't take the focus, and closing couldn't give it back.
      const now = [...document.querySelectorAll<HTMLElement>(`.${pressed.className}`)].find((one) => one.getClientRects().length > 0)
      now?.click()
      pressed = null
      countedAt = timeStamp
    }
    // After a touch, the browser still clicks whatever is under the finger by then. That would open help a second time.
    // A click with the keyboard has no detail. One from a screen reader can have it, but doesn't come right after a touch.
    const click = (event: MouseEvent) => {
      if (event.timeStamp > countedAt + 500 || event.detail === 0) return
      event.preventDefault()
      event.stopImmediatePropagation()
    }
    document.addEventListener('pointerdown', press)
    document.addEventListener('pointerup', release)
    document.addEventListener('click', click, true)
    return () => {
      document.removeEventListener('pointerdown', press)
      document.removeEventListener('pointerup', release)
      document.removeEventListener('click', click, true)
    }
  }, [])
}

/**
 * Safari gives a button or a link no focus when it is clicked or tapped. So after a question or help has closed, it
 * would not know where the user was. Every other browser has done this already by then, and none of them
 * draws a ring around it.
 */
export function useFocusOnClick(): void {
  useEffect(() => {
    const click = ({ target }: Event) => {
      const control = target instanceof Element ? target.closest<HTMLElement>('button, a[href]') : null
      if (control !== document.activeElement) control?.focus({ preventScroll: true, focusVisible: false })
    }
    // Before the button does its work, which may move the focus elsewhere.
    document.addEventListener('click', click, true)
    return () => document.removeEventListener('click', click, true)
  }, [])
}

export const CoveredContext = createContext(false)

/** True while help or SOS lies on top of this screen. A player pauses then. */
export const useCovered = (): boolean => use(CoveredContext)

/** Sends the user elsewhere, but not while help or SOS lies on top: a new address would close it. */
export const Redirect = ({ to }: { to: string }) => (useCovered() ? null : <Navigate to={to} replace />)
