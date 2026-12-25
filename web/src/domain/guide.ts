/** Written steps share the length of an activity equally. The user can move between them at any time. */
export const stepAt = (seconds: number, total: number, count: number): number =>
  Math.min(count - 1, Math.max(0, Math.floor((seconds / total) * count + 1e-6)))

export const stepStart = (index: number, total: number, count: number): number => (index * total) / count

/** 75 becomes "1:15". */
export const clockText = (seconds: number): string => {
  const whole = Math.max(0, Math.round(seconds))
  return `${Math.floor(whole / 60)}:${String(whole % 60).padStart(2, '0')}`
}

export const minutesText = (minutes: number): string => (minutes === 1 ? '1 minute' : `${minutes} minutes`)
