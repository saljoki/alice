import type { ConsentType, HelpAction, HelpContent, HelpResource, RhythmStep, Sos } from '../api/types.ts'

/** The wording of one consent, from config/consents.yaml. */
export type ConsentText = { type: ConsentType; version: string; required: boolean; title: string; text: string }

type Raw = Record<string, unknown>

const text = (source: Raw, key: string, where: string): string => {
  const value = source[key]
  if (typeof value !== 'string' || value.trim() === '') throw new Error(`${where}: "${key}" is missing`)
  return value.trim()
}

const list = (source: unknown, key: string, where: string): Raw[] => {
  const value = (source as Raw | null)?.[key]
  if (!Array.isArray(value) || value.length === 0) throw new Error(`${where}: "${key}" is empty`)
  return value as Raw[]
}

const helpAction = (raw: Raw, where: string): HelpAction => {
  const type = text(raw, 'type', where)
  if (type !== 'call' && type !== 'text' && type !== 'web') throw new Error(`${where}: unknown action "${type}"`)
  const value = text(raw, 'value', where)
  if (type === 'web' ? !value.startsWith('https://') : !/^[0-9]+$/.test(value)) {
    throw new Error(`${where}: "${value}" doesn't fit a ${type} action`)
  }
  const action: HelpAction = { type, value, label: text(raw, 'label', where) }
  return raw.prefill === undefined ? action : { ...action, prefill: text(raw, 'prefill', where) }
}

/** Fails the build rather than shipping a help screen with a gap in it. */
export function parseHelpContent(yaml: unknown): HelpContent {
  const resources = list(yaml, 'resources', 'safety.yaml').map((raw): HelpResource => {
    const id = text(raw, 'id', 'safety.yaml')
    const where = `safety.yaml, ${id}`
    return {
      id,
      name: text(raw, 'name', where),
      description: text(raw, 'description', where),
      hours: text(raw, 'hours', where),
      action: helpAction((raw.action ?? {}) as Raw, where),
    }
  })
  return { message: text(yaml as Raw, 'message', 'safety.yaml'), resources }
}

export function parseConsentTexts(yaml: unknown): ConsentText[] {
  return list(yaml, 'consents', 'consents.yaml').map((raw) => {
    const type = text(raw, 'type', 'consents.yaml')
    if (type !== 'service' && type !== 'health_data' && type !== 'reminders') {
      throw new Error(`consents.yaml: unknown type "${type}"`)
    }
    const where = `consents.yaml, ${type}`
    if (typeof raw.required !== 'boolean') throw new Error(`${where}: "required" is missing`)
    return {
      type,
      version: text(raw, 'version', where),
      required: raw.required,
      title: text(raw, 'title', where),
      text: text(raw, 'text', where),
    }
  })
}

const rhythmStep = (raw: Raw, where: string): RhythmStep => {
  const kind = text(raw, 'kind', where)
  if (kind !== 'in' && kind !== 'hold' && kind !== 'out') throw new Error(`${where}: unknown part of a breath "${kind}"`)
  if (typeof raw.seconds !== 'number') throw new Error(`${where}: "seconds" is missing`)
  return { kind, label: text(raw, 'label', where), seconds: raw.seconds }
}

/** The answer of GET /api/sos for someone without a profile (D-50). The rhythm comes from the full-length activity. */
export function parseSos(sos: unknown, flexiblePlan: unknown, plan: unknown): Sos {
  const activities = list(flexiblePlan, 'activities', 'flexible-plan.yaml')
  const exercises = list(sos, 'activities', 'sos.yaml').map((raw) => {
    const id = text(raw, 'id', 'sos.yaml')
    const where = `sos.yaml, ${id}`
    const lender = activities.find((one) => one.id === raw.rhythmFrom)
    const minutes = list(raw, 'versions', where)[0]?.minutes
    if (typeof minutes !== 'number') throw new Error(`${where}: "minutes" is missing`)
    return {
      id,
      name: text(raw, 'name', where),
      description: text(raw, 'description', where),
      rhythm: list(lender, 'rhythm', `${where}, rhythm of ${String(raw.rhythmFrom)}`).map((step) => rhythmStep(step, where)),
      minutes,
    }
  })
  const suggested = text(((plan as Raw).sos ?? {}) as Raw, 'cyclic_sighing', 'plan.yaml, sos')
  if (!exercises.some((one) => one.id === suggested)) throw new Error(`plan.yaml: ${suggested} isn't in sos.yaml`)
  return { suggested, exercises }
}

/** The neutral wording of the texts that vary by tone, by ID. */
export function parseNeutralTexts(yaml: unknown): Record<string, string> {
  return Object.fromEntries(
    list(yaml, 'texts', 'texts.yaml').map((raw) => {
      const id = text(raw, 'id', 'texts.yaml')
      return [id, text(raw, 'neutral', `texts.yaml, ${id}`)]
    }),
  )
}

/** What a tap on a help resource does. */
export function helpHref(action: HelpAction): string {
  switch (action.type) {
    case 'call':
      return `tel:${action.value}`
    case 'text':
      return action.prefill ? `sms:${action.value}?&body=${encodeURIComponent(action.prefill)}` : `sms:${action.value}`
    case 'web':
      return action.value
  }
}
