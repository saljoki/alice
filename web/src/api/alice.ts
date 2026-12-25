import { download, request } from './client.ts'
import type * as T from './types.ts'

const get = <R>(path: string) => request<R>('GET', path)
const post = <R>(path: string, body?: unknown) => request<R>('POST', path, { body })
const put = <R>(path: string, body: unknown) => request<R>('PUT', path, { body })
const id = encodeURIComponent

/** One function for each endpoint of the contract. */
export const alice = {
  session: () => get<T.Session>('/api/auth/session'),
  requestCode: (email: string) => post<void>('/api/auth/code', { email }),
  verifyCode: (email: string, code: string) => post<T.VerifyResult>('/api/auth/verify', { email, code }),
  abandonSignup: (signupToken: string) =>
    request<void>('POST', '/api/auth/abandon-signup', { body: { signupToken }, keepalive: true }),
  signOut: () => post<void>('/api/auth/sign-out'),
  signOutEverywhere: () => post<void>('/api/auth/sign-out-everywhere'),
  identity: () => get<T.Identity>('/api/identity'),
  requestEmailChange: (newEmail: string) => post<void>('/api/identity/email-change', { newEmail }),
  confirmEmailChange: (code: string) => post<T.Identity>('/api/identity/email-change/confirm', { code }),
  consents: () => get<T.Consents>('/api/consents'),
  decideConsent: (decision: T.ConsentDecision) => post<T.Consents>('/api/consents', decision),

  createAccount: (account: T.NewAccount) => post<T.Me>('/api/account', account),
  me: () => get<T.Me>('/api/me'),
  saveProfile: (profile: T.ProfileUpdate) => put<T.Me>('/api/profile', profile),
  saveTimeZone: (timeZone: string) => put<T.Me>('/api/account/time-zone', { timeZone }),

  assessmentsDue: () => get<T.AssessmentsDue>('/api/assessments/due'),
  questionnaire: (questionnaireId: string) =>
    get<T.Questionnaire>(`/api/assessments/questionnaires/${id(questionnaireId)}`),
  saveAnswers: (questionnaireId: string, answers: T.Answers) =>
    put<T.SavedAnswers>(`/api/assessments/questionnaires/${id(questionnaireId)}/answers`, { answers }),
  completeQuestionnaire: (questionnaireId: string, answers: T.Answers) =>
    post<T.CompletedQuestionnaire>(`/api/assessments/questionnaires/${id(questionnaireId)}/complete`, { answers }),

  saveCheckin: (date: string, checkin: T.CheckinInput) => put<T.SavedCheckin>(`/api/checkins/${id(date)}`, checkin),
  checkins: (days = 14) => get<T.CheckinDays>(`/api/checkins?days=${days}`),

  safetyResources: () => get<T.SafetyResources>('/api/safety/resources'),
  helpOpened: (opened: T.HelpOpened) =>
    request<void>('POST', '/api/safety/help-opened', { body: opened, keepalive: true }),
  safetyCard: () => get<{ show: boolean }>('/api/safety/card'),

  allocation: () => get<T.AllocationState>('/api/allocation'),
  acceptOffer: (offerId: string, changes: Pick<T.PlanChange, 'plan' | 'focusAreas'> = {}) =>
    post<{ current: T.CurrentPlan }>(`/api/allocation/offers/${id(offerId)}/accept`, changes),
  declineOffer: (offerId: string) => post<{ current: T.CurrentPlan }>(`/api/allocation/offers/${id(offerId)}/decline`),
  changePlan: (change: T.PlanChange) => put<{ current: T.CurrentPlan }>('/api/allocation/current', change),
  copy: () => get<T.Copy>('/api/copy'),

  week: () => get<T.Week>('/api/plan/week'),
  alternatives: (slotId: string) =>
    get<{ alternatives: T.ActivitySummary[] }>(`/api/plan/slots/${id(slotId)}/alternatives`),
  swapActivity: (slotId: string, activityId: string) =>
    post<T.Week>(`/api/plan/slots/${id(slotId)}/swap`, { activityId }),
  skipSlot: (slotId: string) => post<T.Week>(`/api/plan/slots/${id(slotId)}/skip`),
  activitySession: (slotId: string) => get<T.ActivitySession>(`/api/plan/slots/${id(slotId)}/session`),
  completeSlot: (slotId: string, completion: T.SlotCompletion) =>
    post<T.Week>(`/api/plan/slots/${id(slotId)}/complete`, completion),
  rateSlot: (slotId: string, rating: number) => post<T.Week>(`/api/plan/slots/${id(slotId)}/rating`, { rating }),
  history: (options: { before?: string; limit?: number } = {}) => {
    const query = new URLSearchParams()
    if (options.before) query.set('before', options.before)
    if (options.limit) query.set('limit', String(options.limit))
    return get<T.History>(`/api/history${query.size > 0 ? `?${query}` : ''}`)
  },
  sos: () => get<T.Sos>('/api/sos'),
  sosUsed: (use: T.SosUse) => post<void>('/api/sos/uses', use),

  programmes: () => get<T.Programmes>('/api/programmes'),
  programmeSession: (sessionId: string, activityId?: string) =>
    get<T.ProgrammeSessionDetail>(`/api/programmes/sessions/${id(sessionId)}${activityId ? `?activityId=${id(activityId)}` : ''}`),
  completeProgrammeSession: (sessionId: string, completion: T.ProgrammeSessionCompletion) =>
    request<{ programmes: T.Programmes }>('POST', `/api/programmes/sessions/${id(sessionId)}/complete`, { body: completion, keepalive: true }),
  updateProgramme: (which: 'calm' | 'add-on', update: T.ProgrammeUpdate) =>
    put<{ programmes: T.Programmes }>(`/api/programmes/${which}`, update),
  startAddOn: (area: T.LifeArea) => post<{ programmes: T.Programmes }>(`/api/programmes/add-ons/${id(area)}/start`),
  declineAddOns: () => post<{ programmes: T.Programmes }>('/api/programmes/add-ons/decline'),

  recordEvents: (events: T.AnalyticsEvent[]) => post<void>('/api/events', { events }),

  exportMyData: () => download('/api/privacy/export'),
  deleteAccount: () => post<{ deletionOn: string }>('/api/privacy/account-deletion', { confirm: true }),
}
