import type {
  AllocationState, Answers, AssessmentsDue, Checkin, Consent, History, Me, Offer, Programmes, ProgrammeSessionCompletion, Week,
} from '../src/api/types.ts'
import { addDays, dayOfWeek } from '../src/domain/dates.ts'
import { activityById, addOnAreas, addOnProgramme, calmProgramme, itemsOf, questionnaires } from './data.ts'

/** Open any page with `?mock=<preset>` to start from that point, for example http://localhost:5173/?mock=offer */
export const presets = {
  'signed-out': 'Nobody is signed in. Any address works, the code is 123456, and known@example.com has an account',
  new: 'Account created, "about you" still to do',
  'new-calm': 'As "new", with the Calm Programme on offer: asks for body measurements and willingness too',
  questionnaires: 'Onboarding questionnaires, the first two done',
  'high-scores': 'Onboarding with one answer left in a questionnaire whose score is high (S3)',
  'last-question': 'Onboarding with only the safety question left',
  offer: 'The first plan is waiting for an answer',
  'offer-calm': 'The first plan is the Calm Programme',
  home: 'Flexible Plan, one of three activities done',
  'core-only': 'Declined the plan',
  'week-done': 'All three activities done and rated',
  distress: 'The next check-in with stress of 9 or more brings up help (S2)',
  'help-card': 'Home shows the help card',
  'week-4': 'Reassessment is due',
  monthly: 'Only the monthly questionnaire is due, and its answers bring up a changed plan',
  reoffer: 'A changed plan is offered after a reassessment',
  calm: 'On the Calm Programme, with an add-on on offer',
  'calm-week-4': 'Calm Programme at the session that ends with questionnaires',
  'calm-last': 'Calm Programme with only the last core session left',
  'calm-paused': 'Calm Programme, paused',
  'calm-left': 'Went back to a Flexible Plan in week 2 of the Calm Programme',
  'add-on-offer': 'Flexible Plan, with an add-on on offer',
  'add-on': 'Flexible Plan with an add-on, two sessions done',
  'add-on-last': 'An add-on with only the closing session left',
  'locked-service': 'Consent to run the service withdrawn',
  'locked-health': 'Health data consent withdrawn',
  'locked-stale': 'Health data consent withdrawn, and the last sign-in was a while ago',
  deletion: 'Account deletion requested',
  'stale-sign-in': 'Export and deletion ask for a fresh sign-in',
} as const
export type Preset = keyof typeof presets

export type State = {
  preset: Preset
  signedIn: boolean
  email: string
  pendingEmail: string | null
  freshSignIn: boolean
  consents: Consent[]
  me: Me
  occasion: AssessmentsDue['occasion']
  answers: Record<string, Answers>
  completed: Set<string>
  checkins: Map<string, Checkin>
  helpCard: boolean
  helpOpened: unknown[]
  allocation: AllocationState
  week: Week
  history: History['items']
  programmes: Programmes
  programmeCompletions: ProgrammeSessionCompletion[]
  sosUses: unknown[]
  events: unknown[]
}

export const today = (): string => new Intl.DateTimeFormat('en-CA', { timeZone: 'Europe/London' }).format(new Date())

const consent = (type: Consent['type'], given: boolean): Consent => ({
  type,
  given,
  wordingVersion: `${type === 'health_data' ? 'health' : type}-draft-1`,
  decidedAt: new Date().toISOString(),
})

const profile: Me['profile'] = {
  sex: 'female',
  daysPerWeek: 4,
  minutesPerDay: 30,
  willingToFollowPlan: null,
  hasBmi: false,
}

export const newMe = (): Me => ({
  accountId: crypto.randomUUID(),
  access: 'active',
  lockedBecause: null,
  deletionOn: null,
  profile: { sex: null, daysPerWeek: null, minutesPerDay: null, willingToFollowPlan: null, hasBmi: false },
  asks: { willingToFollowPlan: false, bodyMeasurements: false },
  timeZone: 'Europe/London',
  today: today(),
})

export const offer = (reason: Offer['reason']): Offer => ({
  id: crypto.randomUUID(),
  reason,
  plan: 'flexible',
  style: ['You tend to like some freedom in how and when you do things.', 'You have room for a little more movement in your week.'],
  focusAreas: reason === 'first' ? ['move'] : ['move', 'connect'],
  sessionsPerWeek: 3,
  minutesPerDay: 30,
  why: ['You told us that your recent days haven’t been very active, so your plan makes room for some gentle movement.'],
  calm: null,
})

export const newWeek = (activityIds: string[], done = 0): Week => {
  const weekStart = addDays(today(), -dayOfWeek(today()))
  return {
    status: 'active',
    weekStart,
    weekEnd: addDays(weekStart, 6),
    done,
    total: activityIds.length,
    doneEver: done,
    slots: activityIds.map((id, index) => ({
      id: crypto.randomUUID(),
      position: index + 1,
      status: index < done ? 'done' : 'planned',
      rating: index < done ? 4 : null,
      activity: activityById(id),
    })),
  }
}

const onCalm = (state: State) => {
  state.me.asks = { willingToFollowPlan: true, bodyMeasurements: true }
  state.me.profile = { ...profile, willingToFollowPlan: true, hasBmi: true }
  state.allocation.current = { plan: 'calm', focusAreas: ['calm'], sessionsPerWeek: 5, minutesPerDay: 30, pace: 'standard', since: addDays(today(), -9) }
  state.week = { status: 'none' }
}

export function stateFor(preset: Preset): State {
  const state: State = {
    preset,
    signedIn: true,
    email: 'someone@example.com',
    pendingEmail: null,
    freshSignIn: true,
    consents: [consent('service', true), consent('health_data', true), consent('reminders', false)],
    me: { ...newMe(), profile },
    occasion: null,
    answers: {},
    completed: new Set(),
    checkins: new Map(),
    helpCard: false,
    helpOpened: [],
    allocation: {
      offer: null,
      current: { plan: 'flexible', focusAreas: ['move'], sessionsPerWeek: 3, minutesPerDay: 30, pace: null, since: addDays(today(), -9) },
    },
    week: newWeek(['MOV-05', 'CAL-02', 'CAL-01'], 1),
    history: ['CAL-05', 'MOV-05', 'CAL-09', 'CAL-01', 'MOV-05', 'CAL-07'].map((id, index) => ({
      id: crypto.randomUUID(),
      activityName: activityById(id).name,
      pillars: activityById(id).pillars,
      completedOn: addDays(today(), -2 * index - 1),
      minutes: activityById(id).minutes,
      rating: index === 2 ? null : 5 - (index % 3),
    })),
    programmes: { calm: null, addOn: null, addOnOffer: null },
    programmeCompletions: [],
    sosUses: [],
    events: [],
  }
  for (const [index, stress] of [5, 6, null, 4, 7, 5, null, 3, 4, 4, 6, 3, 4].entries()) {
    const date = addDays(today(), index - 13)
    if (stress !== null) state.checkins.set(date, { date, stress, mood: 9 - stress })
  }

  const beforePlan = () => {
    state.allocation = { offer: null, current: null }
    state.week = { status: 'none' }
    state.history = []
    state.checkins.clear()
  }
  switch (preset) {
    case 'signed-out':
      state.signedIn = false
      break
    case 'new':
      beforePlan()
      state.me = newMe()
      state.occasion = 'onboarding'
      break
    case 'new-calm':
      beforePlan()
      state.me = { ...newMe(), asks: { willingToFollowPlan: true, bodyMeasurements: true } }
      state.occasion = 'onboarding'
      break
    case 'questionnaires':
      beforePlan()
      state.occasion = 'onboarding'
      state.completed = new Set(['active_days', 'fitness'])
      break
    case 'last-question':
      beforePlan()
      state.occasion = 'onboarding'
      state.completed = new Set(Object.keys(questionnaires).filter((id) => id !== 'safety_question'))
      break
    case 'high-scores':
      beforePlan()
      state.occasion = 'onboarding'
      state.completed = new Set(['active_days', 'fitness', 'loneliness', 'pss10', 'sticsa_state'])
      state.answers.sticsa_trait = Object.fromEntries(itemsOf('sticsa_trait').slice(0, -1).map((item) => [item.id, 4]))
      break
    case 'offer':
      beforePlan()
      state.allocation = { offer: offer('first'), current: null }
      break
    case 'offer-calm':
      beforePlan()
      state.me = { ...state.me, asks: { willingToFollowPlan: true, bodyMeasurements: true }, profile: { ...profile, willingToFollowPlan: true } }
      state.allocation = { offer: { ...offer('first'), plan: 'calm', focusAreas: ['calm'], sessionsPerWeek: 5, calm: { pace: 'standard' } }, current: null }
      break
    case 'home':
      break
    case 'core-only':
      state.week = { status: 'none' }
      state.allocation.current = { plan: 'core_only', focusAreas: [], sessionsPerWeek: null, minutesPerDay: null, pace: null, since: today() }
      break
    case 'week-done':
      state.week = newWeek(['MOV-05', 'CAL-02', 'CAL-01'], 3)
      break
    case 'distress':
      for (let back = 1; back <= 6; back++) state.checkins.set(addDays(today(), -back), { date: addDays(today(), -back), stress: 9, mood: 2 })
      break
    case 'help-card':
      state.helpCard = true
      break
    case 'week-4':
      state.occasion = 'week_4'
      break
    case 'monthly':
      state.occasion = 'monthly'
      break
    case 'reoffer':
      state.allocation.offer = offer('reassessment')
      break
    case 'calm':
      onCalm(state)
      state.programmes = { calm: calmProgramme(addDays(today(), 5)), addOn: null, addOnOffer: { areas: addOnAreas } }
      break
    case 'calm-week-4':
    case 'calm-last': {
      onCalm(state)
      const week = preset === 'calm-last' ? 8 : 4
      state.programmes.calm = calmProgramme(addDays(today(), 5), week, week === 8 ? 2 : 0)
      state.occasion = week === 8 ? 'week_8' : 'week_4'
      break
    }
    case 'calm-paused':
    case 'calm-left': {
      onCalm(state)
      const calm = calmProgramme(addDays(today(), 5))
      calm.status = 'paused'
      for (const week of calm.weeks) {
        week.opensOn = null
        if (week.state === 'open') week.state = 'locked'
        for (const session of week.sessions) if (session.state === 'open') session.state = 'locked'
      }
      state.programmes.calm = calm
      if (preset === 'calm-left') {
        state.allocation.current = { plan: 'flexible', focusAreas: ['calm'], sessionsPerWeek: 3, minutesPerDay: 30, pace: null, since: today() }
        state.week = newWeek(['CAL-01', 'MOV-05', 'CAL-05'])
      }
      break
    }
    case 'add-on-offer':
      state.programmes.addOnOffer = { areas: addOnAreas }
      break
    case 'add-on':
      state.programmes.addOn = addOnProgramme(addOnAreas[0]!, addDays(today(), 4), 2)
      break
    case 'add-on-last':
      state.programmes.addOn = addOnProgramme(addOnAreas[0]!, today(), 4, 1)
      break
    case 'locked-service':
      state.consents[0] = consent('service', false)
      break
    case 'locked-stale':
    case 'locked-health':
      state.consents[1] = consent('health_data', false)
      state.freshSignIn = preset === 'locked-health'
      break
    case 'deletion':
      state.me = { ...state.me, access: 'locked', lockedBecause: 'deletion', deletionOn: addDays(today(), 30) }
      break
    case 'stale-sign-in':
      state.freshSignIn = false
      break
  }
  applyLock(state)
  return state
}

/** Withdrawn consent locks the account, giving it again opens it. */
export function applyLock(state: State): void {
  if (state.me.lockedBecause === 'deletion') return
  const missing = state.consents.find((one) => !one.given && one.type !== 'reminders')?.type
  state.me = {
    ...state.me,
    access: missing ? 'locked' : 'active',
    lockedBecause: missing === 'service' || missing === 'health_data' ? missing : null,
    deletionOn: missing ? addDays(today(), 30) : null,
  }
}
