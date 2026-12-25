export type Units = 'metric' | 'imperial'
export type Entered = { units: Units; cm: string; kg: string; feet: string; inches: string; stone: string; pounds: string }
export type Body = { heightCm: number; weightKg: number }

export const emptyBody: Entered = { units: 'metric', cm: '', kg: '', feet: '', inches: '', stone: '', pounds: '' }

const number = (text: string): number => (text.trim() === '' ? 0 : Number(text.trim().replace(',', '.')))
const oneDecimal = (value: number) => Math.round(value * 10) / 10
/** Someone who enters 5.11 feet means 5 feet and 11 inches, so parts that don’t add up are asked again. */
const parts = (whole: number, rest: number, perWhole: number) => (Number.isInteger(whole) && rest < perWhole ? whole * perWhole + rest : Number.NaN)
const within = (value: number, min: number, max: number) => value >= min && value <= max

/** Null when nothing was entered, which is fine. `problem` when it isn't complete or can't be right. */
export function readBody(entered: Entered): { body: Body | null; problem: 'height' | 'weight' | null } {
  const { units, cm, kg, feet, inches, stone, pounds } = entered
  const metric = units === 'metric'
  if ((metric ? [cm, kg] : [feet, inches, stone, pounds]).every((text) => text.trim() === '')) return { body: null, problem: null }
  const heightCm = oneDecimal(metric ? number(cm) : parts(number(feet), number(inches), 12) * 2.54)
  const weightKg = oneDecimal(metric ? number(kg) : parts(number(stone), number(pounds), 14) * 0.45359237)
  if (!within(heightCm, 100, 250)) return { body: null, problem: 'height' }
  if (!within(weightKg, 25, 400)) return { body: null, problem: 'weight' }
  return { body: { heightCm, weightKg }, problem: null }
}
