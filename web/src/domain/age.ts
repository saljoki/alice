export type AgeAnswer = 'adult' | 'ask_turned_18' | 'too_young' | 'not_a_year'

/** The age rule (D-30). It runs before anything is sent, and only the year is ever kept. */
export function ageAnswer(birthYear: number, currentYear: number): AgeAnswer {
  const age = currentYear - birthYear
  if (!Number.isInteger(birthYear) || age < 0 || age > 120) return 'not_a_year'
  if (age <= 17) return 'too_young'
  return age === 18 ? 'ask_turned_18' : 'adult'
}
