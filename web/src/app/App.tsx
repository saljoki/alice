import { useQueryClient } from '@tanstack/react-query'
import { type ReactNode, useEffect, useLayoutEffect, useRef, useState } from 'react'
import { type Location, Outlet, Route, Routes, ScrollRestoration, useLocation, useNavigate } from 'react-router'
import { HelpPage } from '../features/help/HelpPage.tsx'
import { HistoryPage } from '../features/history/HistoryPage.tsx'
import { HomePage } from '../features/home/HomePage.tsx'
import { AboutYouPage } from '../features/onboarding/AboutYouPage.tsx'
import { JoinPage } from '../features/onboarding/JoinPage.tsx'
import { LockedPage } from '../features/onboarding/LockedPage.tsx'
import { SignInPage } from '../features/onboarding/SignInPage.tsx'
import { WelcomePage } from '../features/onboarding/WelcomePage.tsx'
import { OfferPage } from '../features/plan/OfferPage.tsx'
import { PlanPage } from '../features/plan/PlanPage.tsx'
import { SwapPage } from '../features/plan/SwapPage.tsx'
import { publicRoutes } from '../features/public/publicRoutes.tsx'
import { SosPage } from '../features/sos/SosPage.tsx'
import { sendWaitingHelpLog } from '../domain/helpLog.ts'
import { sendWaitingSosLog } from '../domain/sosLog.ts'
import { entryScreenOf, isOpenToAll, redirectFor } from '../domain/standing.ts'
import { saveWaitingActivities, useOwner, useStanding } from '../queries/queries.ts'
import { Failed, Loading } from '../ui/Loaded.tsx'
import { CoveredContext, CurrentLocation, HelpControl, type OverlayState, Redirect, SosControl, useFocusOnClick, useKeepPresses, useMoveOnLater } from './controls.tsx'
import { FocusFrame, MainFrame, OverlayFrame } from './frames.tsx'
import { kitRoute } from './kitRoute.tsx'
import {
  AccountPage,
  PlanSettingsPage,
  PrivacyPage,
  ProgrammePage,
  ProgrammeSessionPage,
  QuestionnairePage,
  QuestionnairesPage,
  SessionPage,
  SettingsPage,
} from './laterScreens.ts'
import { NotFoundPage } from './NotFoundPage.tsx'
import { Page } from './Page.tsx'

/** Sends everyone to where they should be. No screen has to check that itself. */
function Gate() {
  const { pathname } = useLocation()
  const state = useStanding()
  const [opened, setOpened] = useState(false)
  if (state.status === 'ready' && !opened) setOpened(true)
  // The session can end while someone writes. The journal has to be there still, to ask before the words are gone, and
  // also once they have signed in again. If somebody else does, what it needs is no longer loaded, and it goes.
  const mayHoldWords = opened && entryScreenOf(pathname) === 'session'
  const redirect = state.status === 'ready' ? redirectFor(state.standing, pathname) : null
  return (
    <>
      {mayHoldWords || (state.status === 'ready' && redirect === null) ? (
        <Outlet />
      ) : (
        // Also on the way to another screen: help and SOS are there at every moment.
        <FocusFrame>
          {state.status === 'error' ? (
            <Page title="Alice can’t open just now">
              <Failed error={state.error} onRetry={state.retry} />
              <p>SOS and help still work. You can open both at the top.</p>
            </Page>
          ) : (
            <Loading />
          )}
        </FocusFrame>
      )}
      {redirect === null ? null : <Redirect to={redirect} />}
    </>
  )
}

const screens = (
  <Route element={<Gate />}>
    <Route element={<FocusFrame scene />}>
      <Route path="welcome" element={<WelcomePage />} />
      <Route path="join" element={<JoinPage />} />
      <Route path="sign-in" element={<SignInPage />} />
      <Route path="about-you" element={<AboutYouPage />} />
      <Route path="your-plan" element={<OfferPage />} />
      <Route path="locked" element={<LockedPage />} />
    </Route>
    <Route element={<FocusFrame />}>
      <Route path="questionnaires" element={<QuestionnairesPage />} />
      <Route path="questionnaires/:questionnaireId" element={<QuestionnairePage />} />
      <Route path="plan/:slotId/session" element={<SessionPage />} />
      <Route path="programme/sessions/:sessionId" element={<ProgrammeSessionPage />} />
    </Route>
    <Route element={<MainFrame />}>
      <Route index element={<HomePage />} />
      <Route path="plan" element={<PlanPage />} />
      <Route path="plan/:slotId/swap" element={<SwapPage />} />
      <Route path="history" element={<HistoryPage />} />
      <Route path="programme" element={<ProgrammePage />} />
      <Route path="settings" element={<SettingsPage />} />
      <Route path="settings/plan" element={<PlanSettingsPage />} />
      <Route path="settings/account" element={<AccountPage />} />
      <Route path="settings/privacy" element={<PrivacyPage />} />
      <Route path="*" element={<NotFoundPage />} />
    </Route>
  </Route>
)

function Overlay({ path, state }: { path: string; state: OverlayState | null }) {
  const navigate = useNavigate()
  const onClose = state?.background ? () => void navigate(-1) : null
  const [label, other, page]: [string, ReactNode, ReactNode] =
    path === '/sos' ? ['SOS', <HelpControl key="help" />, <SosPage key="sos" />] : ['Help', <SosControl key="sos" />, <HelpPage key="help" />]
  return (
    <OverlayFrame key={path} label={label} closeLabel={state?.notice ? 'Continue' : 'Close'} onClose={onClose} other={other}>
      {page}
    </OverlayFrame>
  )
}

/** Help and SOS don't go through the gate: they work signed out, locked and with no network. */
export function App() {
  const location = useLocation()
  const current = useRef(location)
  useLayoutEffect(() => {
    current.current = location
  }, [location])
  const state = location.state as OverlayState | null
  const overlay = isOpenToAll(location.pathname)
  const below = overlay ? state?.background : location
  const client = useQueryClient()
  const owner = useOwner()
  useKeepPresses()
  useFocusOnClick()
  useMoveOnLater(overlay)
  useEffect(() => {
    void sendWaitingHelpLog(owner)
    void sendWaitingSosLog(owner)
    void saveWaitingActivities(client)
  }, [client, owner])
  return (
    <CurrentLocation value={current}>
      {below ? (
        <CoveredContext value={overlay}>
          <Routes location={below as Location}>
            {kitRoute}
            {publicRoutes}
            {screens}
          </Routes>
        </CoveredContext>
      ) : null}
      {overlay ? <Overlay path={location.pathname} state={state} /> : null}
      <ScrollRestoration />
    </CurrentLocation>
  )
}
