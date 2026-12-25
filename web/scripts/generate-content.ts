/**
 * Turns the safety and consent texts in config/ into JSON that is bundled with the app, so that help and the
 * wording of a consent never depend on the network. The YAML files stay the only place where the texts are edited.
 */
import { mkdirSync, readFileSync, writeFileSync } from 'node:fs'
import { fileURLToPath } from 'node:url'
import { parse } from 'yaml'
import { parseConsentTexts, parseHelpContent } from '../src/domain/content.ts'

const path = (relative: string) => fileURLToPath(new URL(relative, import.meta.url))
const read = (name: string): unknown => parse(readFileSync(path(`../../config/${name}`), 'utf8'))
const write = (name: string, content: unknown) =>
  writeFileSync(path(`../src/generated/${name}`), `${JSON.stringify(content, null, 2)}\n`)

mkdirSync(path('../src/generated'), { recursive: true })
write('safety.json', parseHelpContent(read('safety.yaml')))
write('consents.json', parseConsentTexts(read('consents.yaml')))
