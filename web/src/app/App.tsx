import { useQuery } from '@tanstack/react-query'
import { type ReactNode, useEffect } from 'react'
import { type Location, Outlet, Route, Routes, ScrollRestoration, useLocation, useNavigate } from 'react-router'
import { QuestionnairePage } from '../features/assessment/QuestionnairePage.tsx'
import { QuestionnairesPage } from '../features/assessment/QuestionnairesPage.tsx'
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
import { SessionPage } from '../features/plan/SessionPage.tsx'
import { SwapPage } from '../features/plan/SwapPage.tsx'
import { publicRoutes } from '../features/public/publicRoutes.tsx'
import { ProgrammePage } from '../features/programme/ProgrammePage.tsx'
import { ProgrammeSessionPage } from '../features/programme/ProgrammeSessionPage.tsx'
import { AccountPage } from '../features/settings/AccountPage.tsx'
import { PlanSettingsPage } from '../features/settings/PlanSettingsPage.tsx'
import { PrivacyPage } from '../features/settings/PrivacyPage.tsx'
import { SettingsPage } from '../features/settings/SettingsPage.tsx'
import { SosPage } from '../features/sos/SosPage.tsx'
import { sendWaitingHelpLog } from '../domain/helpLog.ts'
import { sendWaitingSosLog } from '../domain/sosLog.ts'
import { isOpenToAll, redirectFor } from '../domain/standing.ts'
import { queries, useStanding } from '../queries/queries.ts'
import { Failed, Loading } from '../ui/Loaded.tsx'
import { CoveredContext, HelpControl, type OverlayState, Redirect, SosControl } from './controls.tsx'
import { FocusFrame, MainFrame, OverlayFrame } from './frames.tsx'
import { kitRoute } from './kitRoute.tsx'
import { NotFoundPage } from './NotFoundPage.tsx'

/** Sends everyone to where they should be. No screen has to check that itself. */
function Gate() {
  const { pathname } = useLocation()
  const state = useStanding()
  if (state.status === 'ready') {
    const redirect = redirectFor(state.standing, pathname)
    return redirect === null ? <Outlet /> : <Redirect to={redirect} />
  }
  return (
    <FocusFrame>
      {state.status === 'error' ? <Failed error={state.error} onRetry={state.retry} /> : <Loading />}
    </FocusFrame>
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
  const state = location.state as OverlayState | null
  const overlay = isOpenToAll(location.pathname)
  const below = overlay ? state?.background : location
  const signedIn = useQuery(queries.session()).data?.signedIn
  useEffect(() => {
    void sendWaitingHelpLog(signedIn)
    void sendWaitingSosLog(signedIn)
  }, [signedIn])
  return (
    <>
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
    </>
  )
}
