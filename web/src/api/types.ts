/** The API contract. Field names and values are exactly what the backend sends. */

export type SafetyNotice = { trigger: 's1' | 's2' | 's3' | 's4'; display: 'screen' | 'card' }
export type Pillar = 'move' | 'connect' | 'calm'

// identity
export type Session = { signedIn: boolean }
export type VerifyResult = { status: 'signed_in' } | { status: 'new'; signupToken: string }
export type Identity = { email: string }
export type ConsentType = 'service' | 'health_data' | 'reminders'
export type Consent = { type: ConsentType; given: boolean; wordingVersion: string; decidedAt: string }
export type ConsentDecision = { type: ConsentType; given: boolean; wordingVersion: string }
export type Consents = { consents: Consent[] }

// account
export type NewAccount = {
  signupToken: string
  birthYear: number
  turned18: boolean
  timeZone: string
  consents: ConsentDecision[]
}
export type Sex = 'female' | 'male' | 'intersex' | 'prefer_not_to_say'
export type Me = {
  /** Opaque. Only to tell whose the records are that wait in this browser. */
  accountId: string
  access: 'active' | 'locked'
  lockedBecause: null | 'service' | 'health_data' | 'deletion'
  deletionOn: string | null
  profile: {
    sex: Sex | null
    daysPerWeek: number | null
    minutesPerDay: number | null
    willingToFollowPlan: boolean | null
    hasBmi: boolean
  }
  asks: { willingToFollowPlan: boolean; bodyMeasurements: boolean }
  timeZone: string
  today: string
}
export type ProfileUpdate = {
  sex?: Sex
  daysPerWeek: number
  minutesPerDay: number
  willingToFollowPlan?: boolean
  heightCm?: number
  weightKg?: number
}

// assessment
export type QuestionnaireStatus = 'not_started' | 'in_progress' | 'done'
export type DueQuestionnaire = {
  id: string
  title: string
  itemCount: number
  answered: number
  status: QuestionnaireStatus
}
export type AssessmentsDue = {
  occasion: 'onboarding' | 'week_4' | 'week_8' | 'monthly' | null
  questionnaires: DueQuestionnaire[]
  itemsTotal: number
  itemsAnswered: number
  next: string | null
}
export type Answers = Record<string, number>
export type Scale =
  | { type: 'choice'; options: { value: number; label: string }[] }
  | { type: 'slider'; min: number; max: number; minLabel: string; maxLabel: string }
  | { type: 'yes_no' }
export type Questionnaire = {
  id: string
  version: string
  title: string
  instruction: string
  recall: string | null
  draftWording: boolean
  items: { id: string; text: string }[]
  scale: Scale
  answers: Answers
  expiresAt: string | null
}
export type SavedAnswers = { answered: number; expiresAt: string | null }
export type CompletedQuestionnaire = { next: string | null; safety: SafetyNotice | null; finished: boolean }

// checkin
export type Checkin = { date: string; stress: number; mood: number }
export type CheckinInput = { stress: number; mood: number; recordedAt: string }
export type SavedCheckin = { checkin: Checkin; safety: SafetyNotice | null }
export type CheckinDays = {
  today: string
  days: { date: string; checkin: { stress: number; mood: number } | null }[]
}

// safety
export type HelpAction = { type: 'call' | 'text' | 'web'; value: string; label: string; prefill?: string }
export type HelpResource = { id: string; name: string; description: string; hours: string; action: HelpAction }
export type HelpContent = { message: string; resources: HelpResource[] }
export type SafetyResources = HelpContent & { version: string }
export type HelpOpened = { id: string; openedAt: string; screen: string }

// allocation
export type Pace = 'standard' | 'gentler'
export type Offer = {
  id: string
  reason: 'first' | 'reassessment'
  plan: 'flexible' | 'calm'
  style: string[]
  focusAreas: Pillar[]
  sessionsPerWeek: number
  minutesPerDay: number
  why: string[]
  calm: { pace: Pace } | null
}
export type CurrentPlan = {
  plan: 'core_only' | 'flexible' | 'calm'
  focusAreas: Pillar[]
  sessionsPerWeek: number | null
  minutesPerDay: number | null
  pace: Pace | null
  since: string
}
export type AllocationState = { offer: Offer | null; current: CurrentPlan | null }
export type PlanChange = { plan?: CurrentPlan['plan']; focusAreas?: Pillar[]; pace?: Pace }
export type Copy = Record<string, string>

// plan
export type ActivitySummary = {
  id: string
  name: string
  pillars: Pillar[]
  kind: 'guided' | 'breathing' | 'journal' | 'away' | 'learn'
  minutes: number
  summary: string
}
export type Slot = {
  id: string
  position: number
  status: 'planned' | 'done' | 'skipped'
  rating: number | null
  activity: ActivitySummary
}
export type ActiveWeek = {
  status: 'active'
  weekStart: string
  weekEnd: string
  done: number
  total: number
  /** Every activity ever finished, repeats included. */
  doneEver: number
  slots: Slot[]
}
export type Week = ActiveWeek | { status: 'none' }
export type RhythmStep = { kind: 'in' | 'hold' | 'out'; label: string; seconds: number }
export type ActivitySession = {
  slotId: string
  activity: ActivitySummary
  version: { id: string; minutes: number; eyesOpen: boolean }
  steps: string[]
  prompts: string[]
  rhythm: RhythmStep[]
  audioUrl: string | null
  disclaimer: string | null
  draftContent: boolean
}
export type SlotCompletion = {
  completionId: string
  durationSeconds: number
  minutesWalked?: number
  stoppedEarly: boolean
  /** What was done. The slot may have another activity by now. */
  activityId: string
  /** Counts on this day, however late it arrives. */
  finishedAt?: string
}
export type History = {
  items: {
    id: string
    activityName: string
    pillars: Pillar[]
    completedOn: string
    minutes: number
    rating: number | null
  }[]
}
export type SosExercise = { id: string; name: string; description: string; rhythm: RhythmStep[]; minutes: number }
export type Sos = { suggested: string; exercises: SosExercise[] }
export type SosUse = {
  id: string
  exerciseId: string
  durationSeconds: number
  before: number | null
  after: number | null
  usedAt: string
  entryScreen: string
}

// programme
export type ProgrammeSession = {
  id: string
  title: string
  core: boolean
  minutes: number
  state: 'done' | 'open' | 'locked'
}
export type ProgrammeProgress = {
  programmeId: string
  title: string
  status: 'active' | 'paused' | 'finished'
  pace: Pace
  sessionsPerWeek: number
  currentWeek: number
  weeks: {
    number: number
    theme: string
    state: 'done' | 'open' | 'locked'
    opensOn: string | null
    sessions: ProgrammeSession[]
  }[]
}
export type LifeArea = 'money' | 'work' | 'uncertainty' | 'health' | 'other'
export type AddOnArea = { area: LifeArea; title: string; description: string }
export type Programmes = {
  calm: ProgrammeProgress | null
  addOn: ProgrammeProgress | null
  addOnOffer: { areas: AddOnArea[] } | null
}
/** `questions` stands for the questionnaires that are due, `area_rating` for one rating from 0 to 10. */
export type ProgrammePart =
  | ({ type: 'activity' } & Omit<ActivitySession, 'slotId'>)
  | { type: 'questions' }
  | { type: 'area_rating'; area: LifeArea }
export type ProgrammeSessionDetail = {
  id: string
  title: string
  minutes: number
  parts: ProgrammePart[]
  /** Not empty: ask the user to pick one, then ask for the session again with the ID of that activity. */
  choices: ActivitySummary[]
}
export type ProgrammeSessionCompletion = {
  completionId: string
  durationSeconds: number
  activityId?: string
  rating?: number
  /** 0 to 10, for sessions with an `area_rating` part. */
  areaRating?: number
}
export type ProgrammeUpdate = { pace?: Pace; sessionsPerWeek?: number; status?: 'active' | 'paused' }

// analytics
export type AnalyticsEvent = {
  id: string
  name: string
  occurredAt: string
  properties: Record<string, string | number | boolean>
}
