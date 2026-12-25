import { expect, it } from 'vitest'
import { addDays, dayIn, dayOfWeek, deviceTimeZone, fullDay, longDay } from './dates.ts'

it('keeps a local day the same day everywhere', () => {
  expect(longDay('2026-03-29')).toBe('Sunday 29 March')
  expect(addDays('2026-02-27', 2)).toBe('2026-03-01')
  expect(addDays('2026-10-25', 1)).toBe('2026-10-26')
  expect([dayOfWeek('2026-01-05'), dayOfWeek('2026-01-11')]).toEqual([0, 6])
})

it('finds the local day of an instant in the user’s time zone', () => {
  expect(dayIn('2026-07-01T23:30:00Z', 'Europe/London')).toBe('2026-07-02')
  expect(dayIn('2026-12-31T23:30:00Z', 'Europe/London')).toBe('2026-12-31')
  expect(dayIn('2026-12-31T23:30:00Z', 'Asia/Tokyo')).toBe('2027-01-01')
  expect(fullDay('2027-01-01')).toBe('1 January 2027')
})

it('a browser that doesn’t know its time zone gets London', () => {
  expect(deviceTimeZone('Asia/Calcutta')).toBe('Asia/Calcutta')
  expect(deviceTimeZone('Etc/Unknown')).toBe('Europe/London')
  expect(deviceTimeZone('+05:30')).toBe('Europe/London')
})
