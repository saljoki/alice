import type { ConsentType, HelpAction, HelpContent, HelpResource } from '../api/types.ts'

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
