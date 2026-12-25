import { readFileSync } from 'node:fs'
import { describe, expect, it } from 'vitest'

const css = readFileSync('src/styles/tokens.css', 'utf8')
const tokens = new Map(
  [...css.matchAll(/--([\w-]+): light-dark\((#\w{6}), (#\w{6})\)/g)].map(([, name, light, dark]) => [name, { light, dark }]),
)

const luminance = (hex: string): number => {
  const [red = 0, green = 0, blue = 0] = [1, 3, 5]
    .map((start) => Number.parseInt(hex.slice(start, start + 2), 16) / 255)
    .map((part) => (part <= 0.04045 ? part / 12.92 : ((part + 0.055) / 1.055) ** 2.4))
  return 0.2126 * red + 0.7152 * green + 0.0722 * blue
}
const contrast = (a: string, b: string): number => {
  const [low = 0, high = 0] = [luminance(a), luminance(b)].toSorted((x, y) => x - y)
  return (high + 0.05) / (low + 0.05)
}

const text: [string, string[]][] = [
  ['ink', ['ground', 'surface', 'sunken', 'move-tint', 'connect-tint', 'calm-tint', 'help-tint', 'good-tint']],
  ['ink-soft', ['ground', 'surface', 'sunken', 'calm-tint', 'help-tint']],
  ['action', ['ground', 'surface']],
  ['on-action', ['action', 'action-hover']],
  ['on-pillar', ['move', 'connect', 'calm']],
  ['move-ink', ['ground', 'surface', 'move-tint', 'calm-tint']],
  ['connect-ink', ['ground', 'surface', 'connect-tint', 'calm-tint']],
  ['calm-ink', ['ground', 'surface', 'calm-tint']],
  ['help', ['ground', 'surface', 'help-tint']],
  ['good', ['ground', 'surface', 'good-tint']],
]
const controls: [string, string[]][] = [
  ['line-strong', ['ground', 'surface']],
  ['focus', ['ground', 'surface', 'sunken']],
]

const check = (pairs: [string, string[]][], least: number) => {
  for (const [front, backs] of pairs) {
    for (const back of backs) {
      it.each(['light', 'dark'] as const)(`${front} on ${back} in %s`, (theme) => {
        const a = tokens.get(front)?.[theme]
        const b = tokens.get(back)?.[theme]
        expect(contrast(a ?? '', b ?? '')).toBeGreaterThanOrEqual(least)
      })
    }
  }
}
describe('text has a contrast of at least 4.5 to 1', () => check(text, 4.5))
describe('borders and focus rings have a contrast of at least 3 to 1', () => check(controls, 3))
