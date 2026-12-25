import type { ActiveWeek, Answers, AssessmentsDue, ConsentDecision, PlanChange, ProgrammeProgress, ProgrammeSessionCompletion, ProgrammeUpdate, Slot, SlotCompletion } from '../src/api/types.ts'
import { hasCompleteProfile } from '../src/domain/standing.ts'
import { addDays, dayIn } from '../src/domain/dates.ts'
import { parseHelpContent } from '../src/domain/content.ts'
import { activities, activityById, addOnAreas, addOnProgramme, calmProgramme, itemsOf, occasions, programmeContent, questionnaires, sessionOf, sos } from './data.ts'
import { applyLock, newMe, newWeek, offer, type State, today } from './state.ts'

export type Answer = { status: number; body?: unknown }
type Input = { state: State; path: string[]; query: URLSearchParams; body: unknown }
type Handler = (input: Input) => Answer | unknown

export class Refusal extends Error {
  readonly status: number
  readonly body: unknown
  constructor(status: number, code: string, extra: object = {}) {
    super(code)
    this.status = status
    this.body = { type: 'about:blank', status, code, ...extra }
  }
}

const reply = (status: number, body?: unknown): Answer => ({ status, body })
const nothing = reply(204)
const isAnswer = (value: unknown): value is Answer => typeof value === 'object' && value !== null && typeof (value as Answer).status === 'number'

const open = (path: string) => ['/auth/', '/safety/resources'].some((prefix) => path.startsWith(prefix)) || path === '/account'
const openWhileLocked = (path: string) => open(path) || ['/me', '/consents'].includes(path) || path.startsWith('/privacy/')

const due = (state: State): AssessmentsDue => {
  const ids = state.occasion ? occasions[state.occasion] : []
  const list = ids.map((id) => {
    const itemCount = itemsOf(id).length
    const answered = state.completed.has(id) ? itemCount : Object.keys(state.answers[id] ?? {}).length
    const status = state.completed.has(id) ? 'done' : answered > 0 ? 'in_progress' : 'not_started'
    return { id, title: questionnaires[id]?.title ?? id, itemCount, answered, status } as const
  })
  return {
    occasion: state.occasion,
    questionnaires: list,
    itemsTotal: list.reduce((sum, one) => sum + one.itemCount, 0),
    itemsAnswered: list.reduce((sum, one) => sum + one.answered, 0),
    next: list.find((one) => one.status !== 'done')?.id ?? null,
  }
}

const activeWeek = (state: State): ActiveWeek => {
  if (state.week.status !== 'active') throw new Refusal(404, 'not_found')
  return state.week
}
const slotOf = (state: State, id: string | undefined): Slot => {
  const slot = activeWeek(state).slots.find((one) => one.id === id)
  if (!slot) throw new Refusal(404, 'not_found')
  return slot
}
const counted = (state: State): ActiveWeek => {
  const week = activeWeek(state)
  week.done = week.slots.filter((slot) => slot.status === 'done').length
  return week
}

const setPlan = (state: State, change: PlanChange) => {
  const before = state.allocation.current
  const plan = change.plan ?? before?.plan ?? 'flexible'
  const focusAreas = change.focusAreas ?? before?.focusAreas ?? ['calm']
  const active = plan !== 'core_only'
  state.allocation.current = {
    plan,
    focusAreas,
    sessionsPerWeek: active ? 3 : null,
    minutesPerDay: active ? state.me.profile.minutesPerDay : null,
    pace: plan === 'calm' ? (change.pace ?? before?.pace ?? 'standard') : null,
    since: today(),
  }
  if (plan === 'flexible' && state.week.status === 'none') state.week = newWeek(['MOV-05', 'CAL-01', 'CAL-06'])
  if (plan === 'core_only') state.week = { status: 'none' }
  if (plan === 'calm') {
    state.week = { status: 'none' }
    // Someone who finished it and left starts from the beginning.
    if (state.programmes.calm?.status === 'finished' && before?.plan !== 'calm') state.programmes.calm = null
    state.programmes.calm ??= calmProgramme(addDays(today(), 7), 1)
  }
  // The programme follows the plan: any other plan sets it aside, and coming back resumes it.
  if (state.programmes.calm && state.programmes.calm.status !== 'finished') {
    state.programmes.calm.status = plan === 'calm' ? 'active' : 'paused'
    openWhatIsNext(state.programmes.calm)
  }
  return { current: state.allocation.current }
}

let helpYaml: unknown = null
export const setHelpContent = (yaml: unknown) => (helpYaml = yaml)

const requireFreshSignIn = (state: State) => {
  if (!state.freshSignIn) throw new Refusal(403, 'fresh_sign_in_required')
}

/** The next session opens when the core sessions before it are done. Nothing new is open while it is paused. */
const openWhatIsNext = (programme: ProgrammeProgress) => {
  const active = programme.status === 'active'
  for (const week of programme.weeks) {
    let coresDone = true
    for (const session of week.sessions) {
      if (session.state !== 'done') session.state = active && week.number <= programme.currentWeek && coresDone ? 'open' : 'locked'
      if (session.core) coresDone &&= session.state === 'done'
    }
    week.state = coresDone ? 'done' : active && week.number <= programme.currentWeek ? 'open' : 'locked'
    if (coresDone && week.number === programme.currentWeek) {
      const next = programme.weeks[week.number]
      if (next && next.state === 'locked') next.opensOn = addDays(today(), 5)
    }
  }
  if (programme.weeks.every((week) => week.state === 'done')) programme.status = 'finished'
}

const programmeSessionOf = (state: State, id: string | undefined) => {
  for (const programme of [state.programmes.calm, state.programmes.addOn]) {
    const session = programme?.weeks.flatMap((week) => week.sessions).find((one) => one.id === id)
    if (programme && session) return { programme, session }
  }
  throw new Refusal(404, 'not_found')
}

const programmeOf = (state: State, which: string | undefined) => {
  const programme = which === 'calm' ? state.programmes.calm : state.programmes.addOn
  if (!programme) throw new Refusal(404, 'not_found')
  return programme
}

/** `*` stands for one part of the path, which the handler finds in `path`. */
const handlers: Record<string, Handler> = {
  'GET /auth/session': ({ state }) => ({ signedIn: state.signedIn }),
  'POST /auth/code': () => reply(202),
  'POST /auth/verify': ({ state, body }) => {
    const { email, code } = body as { email: string; code: string }
    if (code !== '123456') throw new Refusal(422, 'invalid_code')
    // Someone who is signed in confirms who they are, for an export or a deletion.
    const known = email.startsWith('known') || (state.signedIn && email === state.email)
    if (known || !state.signedIn) state.email = email
    if (!known) return { status: 'new', signupToken: 'mock-signup-token' }
    state.signedIn = true
    state.freshSignIn = true
    return reply(200, { status: 'signed_in' })
  },
  'POST /auth/abandon-signup': () => nothing,
  'POST /auth/sign-out': ({ state }) => {
    state.signedIn = false
    return nothing
  },
  'POST /auth/sign-out-everywhere': ({ state }) => {
    if (!state.signedIn) return reply(401)
    state.signedIn = false
    return nothing
  },
  'GET /identity': ({ state }) => ({ email: state.email }),
  'POST /identity/email-change': ({ state, body }) => {
    requireFreshSignIn(state)
    state.pendingEmail = (body as { newEmail: string }).newEmail
    return reply(202)
  },
  'POST /identity/email-change/confirm': ({ state, body }) => {
    if ((body as { code: string }).code !== '123456' || !state.pendingEmail) throw new Refusal(422, 'invalid_code')
    if (state.pendingEmail.startsWith('known')) throw new Refusal(409, 'email_in_use')
    state.email = state.pendingEmail
    state.pendingEmail = null
    return { email: state.email }
  },
  'GET /consents': ({ state }) => ({ consents: state.consents }),
  'POST /consents': ({ state, body }) => {
    const decision = body as ConsentDecision
    state.consents = state.consents.map((one) =>
      one.type === decision.type ? { ...decision, decidedAt: new Date().toISOString() } : one,
    )
    applyLock(state)
    return { consents: state.consents }
  },

  'POST /account': ({ state, body }) => {
    const { signupToken, birthYear, turned18, consents } = body as {
      signupToken: string; birthYear: number; turned18: boolean; consents: ConsentDecision[]
    }
    if (signupToken !== 'mock-signup-token') throw new Refusal(422, 'invalid_signup_token')
    const age = Number(today().slice(0, 4)) - birthYear
    if (age <= 17 || (age === 18 && !turned18)) throw new Refusal(422, 'under_18')
    const given = (type: string) => consents.some((one) => one.type === type && one.given)
    if (!given('service') || !given('health_data')) throw new Refusal(422, 'consent_required')
    state.signedIn = true
    state.me = newMe()
    state.consents = consents.map((one) => ({ ...one, decidedAt: new Date().toISOString() }))
    state.occasion = 'onboarding'
    state.allocation = { offer: null, current: null }
    state.week = { status: 'none' }
    state.history = []
    state.checkins.clear()
    return reply(201, state.me)
  },
  'GET /me': ({ state }) => state.me,
  'PUT /profile': ({ state, body }) => {
    const { heightCm, weightKg, ...profile } = body as Record<string, unknown>
    state.me.profile = { ...state.me.profile, ...profile, hasBmi: state.me.profile.hasBmi || (heightCm !== undefined && weightKg !== undefined) }
    if (!hasCompleteProfile(state.me)) throw new Refusal(400, 'invalid_request')
    return state.me
  },
  'PUT /account/time-zone': ({ state, body }) => {
    state.me.timeZone = (body as { timeZone: string }).timeZone
    return state.me
  },

  'GET /assessments/due': ({ state }) => due(state),
  'GET /assessments/questionnaires/*': ({ state, path }) => {
    const id = path[2] ?? ''
    const blueprint = questionnaires[id]
    if (!blueprint) throw new Refusal(404, 'not_found')
    const { title, instruction, recall, scale } = blueprint
    const answers = state.answers[id] ?? {}
    const expiresAt = Object.keys(answers).length > 0 ? new Date(Date.now() + 86_400_000).toISOString() : null
    return { id, version: 'mock-1', title, instruction, recall, draftWording: true, items: itemsOf(id), scale, answers, expiresAt }
  },
  'PUT /assessments/questionnaires/*/answers': ({ state, path, body }) => {
    const id = path[2] ?? ''
    const answers = { ...state.answers[id], ...(body as { answers: Answers }).answers }
    state.answers[id] = answers
    return { answered: Object.keys(answers).length, expiresAt: new Date(Date.now() + 86_400_000).toISOString() }
  },
  'POST /assessments/questionnaires/*/complete': ({ state, path, body }) => {
    const id = path[2] ?? ''
    const answers = { ...state.answers[id], ...(body as { answers: Answers }).answers }
    const missing = itemsOf(id).map((item) => item.id).filter((item) => answers[item] === undefined)
    if (missing.length > 0) throw new Refusal(422, 'unanswered', { missing })
    state.answers[id] = answers
    state.completed.add(id)
    const { next } = due(state)
    if (next === null) {
      if (state.occasion === 'onboarding') state.allocation = { offer: offer('first'), current: null }
      if (state.occasion === 'monthly') state.allocation.offer = offer('reassessment')
      state.occasion = null
    }
    const saidYes = id === 'safety_question' && Object.values(answers)[0] === 1
    const high = id === 'sticsa_trait' && Object.values(answers).reduce((sum, one) => sum + one, 0) >= 43
    const safety = saidYes ? { trigger: 's1', display: 'screen' } : high ? { trigger: 's3', display: 'screen' } : null
    return { next, safety, finished: next === null }
  },

  'PUT /checkins/*': ({ state, path, body }) => {
    const date = path[1] ?? ''
    if (date > today() || date < addDays(today(), -14)) throw new Refusal(422, 'invalid_date')
    const { stress, mood } = body as { stress: number; mood: number }
    state.checkins.set(date, { date, stress, mood })
    const latest = [...state.checkins.values()].toSorted((a, b) => b.date.localeCompare(a.date)).slice(0, 7)
    const sustained = latest.filter((one) => one.stress >= 9).length >= 5
    const safety = sustained ? { trigger: 's2', display: state.helpCard ? 'card' : 'screen' } : null
    state.helpCard ||= sustained
    return { checkin: { date, stress, mood }, safety }
  },
  'GET /checkins': ({ state, query }) => {
    const days = Number(query.get('days') ?? 14)
    return {
      today: today(),
      days: Array.from({ length: days }, (_, index) => {
        const date = addDays(today(), index - days + 1)
        const checkin = state.checkins.get(date)
        return { date, checkin: checkin ? { stress: checkin.stress, mood: checkin.mood } : null }
      }),
    }
  },

  'GET /safety/resources': () => ({ version: 'mock', ...parseHelpContent(helpYaml) }),
  'POST /safety/help-opened': ({ state, body }) => {
    state.helpOpened.push(body)
    return nothing
  },
  'GET /safety/card': ({ state }) => ({ show: state.helpCard }),

  'GET /allocation': ({ state }) => state.allocation,
  'POST /allocation/offers/*/accept': ({ state, path, body }) => {
    const waiting = state.allocation.offer
    if (!waiting || waiting.id !== path[2]) throw new Refusal(404, 'not_found')
    const changes = body as PlanChange
    state.allocation.offer = null
    return setPlan(state, { plan: changes.plan ?? waiting.plan, focusAreas: changes.focusAreas ?? waiting.focusAreas })
  },
  'POST /allocation/offers/*/decline': ({ state, path }) => {
    if (state.allocation.offer?.id !== path[2]) throw new Refusal(404, 'not_found')
    state.allocation.offer = null
    return state.allocation.current ? { current: state.allocation.current } : setPlan(state, { plan: 'core_only', focusAreas: [] })
  },
  'PUT /allocation/current': ({ state, body }) => setPlan(state, body as PlanChange),
  'GET /copy': () => ({}),

  'GET /plan/week': ({ state }) => state.week,
  'GET /plan/slots/*/alternatives': ({ state, path }) => {
    const current = slotOf(state, path[2]).activity
    const planned = new Set(activeWeek(state).slots.map((slot) => slot.activity.id))
    const others = activities.filter((one) => !planned.has(one.id))
    const same = others.filter((one) => one.pillars.some((pillar) => current.pillars.includes(pillar)))
    return { alternatives: same.length < 2 ? others : same }
  },
  'POST /plan/slots/*/swap': ({ state, path, body }) => {
    slotOf(state, path[2]).activity = activityById((body as { activityId: string }).activityId)
    return activeWeek(state)
  },
  'POST /plan/slots/*/skip': ({ state, path }) => {
    slotOf(state, path[2]).status = 'skipped'
    return counted(state)
  },
  'GET /plan/slots/*/session': ({ state, path }) => {
    const slot = slotOf(state, path[2])
    return { slotId: slot.id, ...sessionOf(slot.activity) }
  },
  'POST /plan/slots/*/complete': ({ state, path, body }) => {
    const asked = slotOf(state, path[2])
    const { completionId, durationSeconds, stoppedEarly, activityId = asked.activity.id, finishedAt } = body as SlotCompletion
    const doneOn = finishedAt && Date.parse(finishedAt) < Date.now() ? dayIn(finishedAt, state.me.timeZone) : today()
    if (doneOn < addDays(today(), -14)) throw new Refusal(422, 'invalid_date')
    if (!stoppedEarly && !state.history.some((one) => one.id === completionId)) {
      const activity = activityById(activityId)
      // Swapped meanwhile: it counts where it is now, or goes back to its place.
      const slot = activeWeek(state).slots.find((one) => one.activity.id === activityId) ?? asked
      if (slot.status !== 'done') slot.activity = activity
      slot.status = 'done'
      activeWeek(state).doneEver++
      state.history.unshift({
        id: completionId,
        activityName: activity.name,
        pillars: activity.pillars,
        completedOn: doneOn,
        minutes: Math.max(1, Math.round(durationSeconds / 60)),
        rating: null,
      })
    }
    return counted(state)
  },
  'POST /plan/slots/*/rating': ({ state, path, body }) => {
    slotOf(state, path[2]).rating = (body as { rating: number }).rating
    return activeWeek(state)
  },
  'GET /history': ({ state, query }) => {
    const start = query.get('before') ? state.history.findIndex((one) => one.id === query.get('before')) + 1 : 0
    return { items: state.history.slice(start, start + Number(query.get('limit') ?? 20)) }
  },
  'GET /sos': () => sos,
  'POST /sos/uses': ({ state, body }) => {
    state.sosUses.push(body)
    return nothing
  },

  'GET /programmes': ({ state }) => state.programmes,
  'GET /programmes/sessions/*': ({ state, path, query }) => {
    const { programme, session } = programmeSessionOf(state, path[2])
    if (session.state === 'locked') throw new Refusal(409, programme.status === 'paused' ? 'programme_paused' : 'session_locked')
    const pick = query.get('activityId')
    const { parts, choices } = programmeContent(programme, session, pick)
    return { id: session.id, title: session.title, minutes: session.minutes, parts: parts.filter((part) => part.type !== 'questions' || state.occasion !== null), choices }
  },
  'POST /programmes/sessions/*/complete': ({ state, path, body }) => {
    const { programme, session } = programmeSessionOf(state, path[2])
    if (session.state === 'locked') throw new Refusal(409, 'session_locked')
    const { areaRating, completionId } = body as ProgrammeSessionCompletion
    if (state.programmeCompletions.some((one) => one.completionId === completionId)) return { programmes: state.programmes }
    state.programmeCompletions.push(body as ProgrammeSessionCompletion)
    session.state = 'done'
    openWhatIsNext(programme)
    // Still rated high at the end: repeat it, or try another (R22).
    if (programme.status === 'finished' && programme === state.programmes.addOn && (areaRating ?? 0) >= 7) {
      state.programmes.addOnOffer = { areas: addOnAreas }
    }
    return { programmes: state.programmes }
  },
  'PUT /programmes/*': ({ state, path, body }) => {
    const programme = programmeOf(state, path[1])
    if (path[1] === 'calm' && state.allocation.current?.plan !== 'calm') throw new Refusal(409, 'not_current_plan')
    const change = body as ProgrammeUpdate
    if (programme.status === 'finished') {
      if (path[1] !== 'calm' || change.status !== 'active') throw new Refusal(409, 'programme_finished')
      state.programmes.calm = calmProgramme(addDays(today(), 7), 1)
      return { programmes: state.programmes }
    }
    Object.assign(programme, change)
    openWhatIsNext(programme)
    // Someone who paused an add-on may start another one in its place.
    if (path[1] === 'add-on' && change.status) {
      const others = addOnAreas.filter(({ area }) => programme.programmeId !== `add_on_${area}`)
      state.programmes.addOnOffer = change.status === 'paused' ? { areas: others } : null
    }
    return { programmes: state.programmes }
  },
  'POST /programmes/add-ons/decline': ({ state }) => {
    state.programmes.addOnOffer = null
    return { programmes: state.programmes }
  },
  'POST /programmes/add-ons/*/start': ({ state, path }) => {
    const area = addOnAreas.find((one) => one.area === path[2])
    if (!area) throw new Refusal(404, 'not_found')
    state.programmes.addOn = addOnProgramme(area, addDays(today(), 7))
    state.programmes.addOnOffer = null
    return { programmes: state.programmes }
  },

  'POST /events': ({ state, body }) => {
    state.events.push(...(body as { events: unknown[] }).events)
    return nothing
  },
  'GET /privacy/export': ({ state }) => {
    requireFreshSignIn(state)
    return { email: state.email, consents: state.consents, checkins: [...state.checkins.values()], history: state.history }
  },
  'POST /privacy/account-deletion': ({ state }) => {
    requireFreshSignIn(state)
    state.me = { ...state.me, access: 'locked', lockedBecause: 'deletion', deletionOn: addDays(today(), 30) }
    return { deletionOn: state.me.deletionOn }
  },
}

const matches = (pattern: string, method: string, path: string): boolean => {
  const [wantedMethod, wantedPath] = pattern.split(' ')
  const wanted = (wantedPath ?? '').split('/')
  const actual = path.split('/')
  return method === wantedMethod && wanted.length === actual.length && wanted.every((part, index) => part === '*' || part === actual[index])
}

export function answer(state: State, method: string, path: string, query: URLSearchParams, body: unknown): Answer {
  if (!state.signedIn && !open(path)) return reply(401)
  if (state.signedIn && state.me.access === 'locked' && !openWhileLocked(path)) {
    return reply(403, { status: 403, code: state.me.lockedBecause === 'deletion' ? 'account_locked' : 'consent_required' })
  }
  const pattern = Object.keys(handlers).find((one) => matches(one, method, path))
  const handler = pattern ? handlers[pattern] : undefined
  if (!handler) return reply(404, { status: 404, code: 'not_found' })
  try {
    const result = handler({ state, path: path.split('/').filter(Boolean), query, body: body ?? {} })
    return isAnswer(result) ? result : reply(200, result)
  } catch (error) {
    if (error instanceof Refusal) return reply(error.status, error.body)
    throw error
  }
}
