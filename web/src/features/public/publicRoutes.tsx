import { Route } from 'react-router'
import { FocusFrame } from '../../app/frames.tsx'
import { AccountDeletionPage } from './AccountDeletionPage.tsx'
import { ExercisePage } from './ExercisePage.tsx'
import { PrivacyNoticePage } from './PrivacyNoticePage.tsx'
import { SupportPage } from './SupportPage.tsx'
import { TermsPage } from './TermsPage.tsx'

/** Outside the gate: everyone can read these, whatever the state of their account. */
export const publicRoutes = (
  <Route element={<FocusFrame />}>
    <Route path="support" element={<SupportPage />} />
    <Route path="privacy" element={<PrivacyNoticePage />} />
    <Route path="terms" element={<TermsPage />} />
    <Route path="exercise" element={<ExercisePage />} />
    <Route path="account-deletion" element={<AccountDeletionPage />} />
  </Route>
)
