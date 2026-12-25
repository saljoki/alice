/**
 * Turns the parts of config/ that must not wait for the network into JSON that is bundled with the app: help, the
 * consents, the SOS exercises and the neutral wording of every text. The YAML files stay the only place to edit them.
 */
import { mkdirSync, readFileSync, writeFileSync } from 'node:fs'
import { fileURLToPath } from 'node:url'
import { parse } from 'yaml'
import { parseConsentTexts, parseHelpContent, parseNeutralTexts, parseSos } from '../src/domain/content.ts'

const path = (relative: string) => fileURLToPath(new URL(relative, import.meta.url))
const read = (name: string): unknown => parse(readFileSync(path(`../../config/${name}`), 'utf8'))
const write = (name: string, content: unknown) =>
  writeFileSync(path(`../src/generated/${name}`), `${JSON.stringify(content, null, 2)}\n`)

mkdirSync(path('../src/generated'), { recursive: true })
write('safety.json', parseHelpContent(read('safety.yaml')))
write('consents.json', parseConsentTexts(read('consents.yaml')))
write('sos.json', parseSos(read('catalogue/sos.yaml'), read('catalogue/flexible-plan.yaml'), read('plan.yaml')))
write('texts.json', parseNeutralTexts(read('texts.yaml')))
