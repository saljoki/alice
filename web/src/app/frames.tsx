import { type ReactNode, useLayoutEffect, useRef } from 'react'
import { Link, NavLink, Outlet } from 'react-router'
import { useNewDay } from '../queries/queries.ts'
import { Button } from '../ui/Button.tsx'
import { CloseIcon, HistoryIcon, HomeIcon, PlanIcon, SettingsIcon } from '../ui/icons.tsx'
import { Landscape } from '../ui/Scene.tsx'
import { HelpControl, SosControl } from './controls.tsx'
import './frames.css'

const SkipLink = () => (
  <a className="skip-link" href="#main">
    Skip to the main content
  </a>
)

const NavItem = ({ to, icon, children }: { to: string; icon: ReactNode; children: ReactNode }) => (
  <NavLink to={to} end={to === '/'} className="nav-link">
    {icon}
    {children}
  </NavLink>
)

/** For daily use: with navigation. */
export function MainFrame() {
  useNewDay()
  return (
    <div className="main-frame">
      <SkipLink />
      <header className="top-bar">
        <Link to="/" className="wordmark">
          Alice
        </Link>
        <HelpControl />
      </header>
      <main id="main" className="content" tabIndex={-1}>
        <Outlet />
      </main>
      <nav className="nav" aria-label="Main">
        <Link to="/" className="wordmark">
          Alice
        </Link>
        <NavItem to="/" icon={<HomeIcon />}>
          Home
        </NavItem>
        <NavItem to="/plan" icon={<PlanIcon />}>
          Plan
        </NavItem>
        <SosControl />
        <NavItem to="/history" icon={<HistoryIcon />}>
          History
        </NavItem>
        <NavItem to="/settings" icon={<SettingsIcon />}>
          Settings
        </NavItem>
        <div className="rail-help">
          <HelpControl />
        </div>
      </nav>
    </div>
  )
}

/** For one thing at a time: joining, questionnaires, an activity. `scene` adds the landscape on large screens. */
export function FocusFrame({ scene = false, children }: { scene?: boolean; children?: ReactNode }) {
  return (
    <div className={`focus-frame${scene ? ' focus-frame-with-scene' : ''}`}>
      <SkipLink />
      <header className="top-bar">
        <Link to="/" className="wordmark">
          Alice
        </Link>
        <div className="top-controls">
          <SosControl />
          <HelpControl />
        </div>
      </header>
      {scene ? (
        <div className="focus-scene">
          <Landscape />
        </div>
      ) : null}
      <main id="main" className="content" tabIndex={-1}>
        {children ?? <Outlet />}
      </main>
    </div>
  )
}

type OverlayProps = { label: string; closeLabel?: string; onClose: (() => void) | null; other: ReactNode; children: ReactNode }

/** Help and SOS. Without `onClose` it was opened from a link, so there is nothing to return to. */
export function OverlayFrame({ label, closeLabel = 'Close', onClose, other, children }: OverlayProps) {
  const ref = useRef<HTMLDialogElement>(null)
  useLayoutEffect(() => {
    const dialog = ref.current
    dialog?.showModal()
    // The browser gives the focus to the first button, which is Close. A second press of Enter would press it.
    dialog?.querySelector('h1')?.focus({ preventScroll: true })
    return () => {
      dialog?.close()
      // The screen below has loaded in the meantime, and the button that was pressed is gone.
      const { activeElement } = document
      if (activeElement === document.body || dialog?.contains(activeElement)) document.querySelector<HTMLElement>('main h1')?.focus({ preventScroll: true })
    }
  }, [])

  const content = (
    <div className="focus-frame">
      <header className="top-bar">
        {onClose ? (
          <Button variant="secondary" onClick={onClose}>
            {closeLabel === 'Close' ? <CloseIcon size={20} /> : null}
            {closeLabel}
          </Button>
        ) : (
          <Link to="/" className="wordmark">
            Alice
          </Link>
        )}
        {other}
      </header>
      {onClose ? <div className="content">{children}</div> : <main className="content">{children}</main>}
    </div>
  )
  if (!onClose) return content
  return (
    <dialog
      ref={ref}
      className="overlay"
      aria-label={label}
      onCancel={(event) => {
        event.preventDefault()
        onClose()
      }}
    >
      {content}
    </dialog>
  )
}
