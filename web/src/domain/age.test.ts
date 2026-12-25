import { expect, it } from 'vitest'
import { ageAnswer } from './age.ts'

it.each([
  [2026, 'too_young'],
  [2009, 'too_young'],
  [2008, 'ask_turned_18'],
  [2007, 'adult'],
  [1906, 'adult'],
  [1905, 'not_a_year'],
  [2027, 'not_a_year'],
  [Number.NaN, 'not_a_year'],
] as const)('someone born in %s in 2026 is %s', (birthYear, expected) => {
  expect(ageAnswer(birthYear, 2026)).toBe(expected)
})
