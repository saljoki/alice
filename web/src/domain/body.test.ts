import { expect, it } from 'vitest'
import { emptyBody, readBody } from './body.ts'

it('reads both ways of measuring', () => {
  expect(readBody({ ...emptyBody, cm: '172', kg: '68,5' })).toEqual({ body: { heightCm: 172, weightKg: 68.5 }, problem: null })
  expect(readBody({ ...emptyBody, units: 'imperial', feet: '5', inches: '8', stone: '10', pounds: '7' })).toEqual({
    body: { heightCm: 172.7, weightKg: 66.7 },
    problem: null,
  })
  expect(readBody({ ...emptyBody, units: 'imperial', feet: '6', stone: '12' }).body).toEqual({ heightCm: 182.9, weightKg: 76.2 })
})

it('accepts nothing at all, but not half of it or a slip', () => {
  expect(readBody(emptyBody)).toEqual({ body: null, problem: null })
  expect(readBody({ ...emptyBody, cm: '172' }).problem).toBe('weight')
  expect(readBody({ ...emptyBody, kg: '70' }).problem).toBe('height')
  expect(readBody({ ...emptyBody, cm: '1.72', kg: '70' }).problem).toBe('height')
  expect(readBody({ ...emptyBody, cm: 'tall', kg: '70' }).problem).toBe('height')
  expect(readBody({ ...emptyBody, cm: '99.9', kg: '70' }).problem).toBe('height')
  expect(readBody({ ...emptyBody, cm: '100', kg: '25' }).problem).toBeNull()
  expect(readBody({ ...emptyBody, cm: '250', kg: '400' }).problem).toBeNull()
  expect(readBody({ ...emptyBody, cm: '170', kg: '24' }).problem).toBe('weight')
  // 5.11 is meant as five feet eleven, not as five feet and one inch.
  expect(readBody({ ...emptyBody, units: 'imperial', feet: '5.11', stone: '12' }).problem).toBe('height')
  expect(readBody({ ...emptyBody, units: 'imperial', feet: '5', inches: '12', stone: '12' }).problem).toBe('height')
  expect(readBody({ ...emptyBody, units: 'imperial', feet: '5', inches: '11.5', stone: '12', pounds: '14' }).problem).toBe('weight')
  expect(readBody({ ...emptyBody, units: 'imperial', feet: '5', inches: '11.5', stone: '12', pounds: '13.5' }).problem).toBeNull()
})
