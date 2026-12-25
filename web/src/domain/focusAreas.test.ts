import { expect, it } from 'vitest'
import { areasOf, focusChoices, focusIdOf } from './focusAreas.ts'

it('finds the mix whatever the order, and knows when there is none', () => {
  for (const choice of focusChoices) expect(focusIdOf(areasOf(choice.id))).toBe(choice.id)
  expect(focusIdOf(['connect', 'move'])).toBe('move+connect')
  expect(focusIdOf(['calm', 'move'])).toBeNull()
  expect(focusIdOf([])).toBeNull()
})
