import { createContext, type ReactNode, use } from 'react'
import { Link, Navigate, useLocation, useNavigate } from 'react-router'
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

/**
 * Shows the help screen because the backend answered with a safety notice whose display is `screen`.
 * `over` is the path to continue on, when that isn't the current one.
 */
export function useShowHelp(): (options?: { over?: string }) => Promise<void> {
  const navigate = useNavigate()
  const location = useLocation()
  return async ({ over } = {}) => {
    if (over) await navigate(over, { replace: true })
    const background: Below = over ? { pathname: over, search: '', hash: '', state: null, key: 'default' } : { ...location }
    await navigate('/help', { state: { background, notice: true } satisfies OverlayState, preventScrollReset: true })
  }
}

export function OverlayLink({ to, className, children }: { to: '/help' | '/sos'; className: string; children: ReactNode }) {
  const location = useLocation()
  const inOverlay = location.pathname === '/help' || location.pathname === '/sos'
  const below = (location.state as OverlayState | null)?.background
  const background = inOverlay ? below : { ...location }
  return (
    <Link
      to={to}
      state={background ? ({ background } satisfies OverlayState) : null}
      replace={inOverlay}
      preventScrollReset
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

export const CoveredContext = createContext(false)

/** True while help or SOS lies on top of this screen. A player pauses then. */
export const useCovered = (): boolean => use(CoveredContext)

/** Sends the user elsewhere, but not while help or SOS lies on top: a new address would close it. */
export const Redirect = ({ to }: { to: string }) => (useCovered() ? null : <Navigate to={to} replace />)
