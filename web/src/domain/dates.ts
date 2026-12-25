/** The backend sends local days as YYYY-MM-DD. They are never turned into an instant in the browser's time zone. */
const utc = (day: string) => new Date(`${day}T00:00:00Z`)
const format = (options: Intl.DateTimeFormatOptions) => {
  const formatter = new Intl.DateTimeFormat('en-GB', { ...options, timeZone: 'UTC' })
  return (day: string) => formatter.format(utc(day))
}

export const longDay = format({ weekday: 'long', day: 'numeric', month: 'long' })
export const shortDay = format({ day: 'numeric', month: 'short' })
export const weekday = format({ weekday: 'long' })

export const addDays = (day: string, count: number): string => {
  const date = utc(day)
  date.setUTCDate(date.getUTCDate() + count)
  return date.toISOString().slice(0, 10)
}

/** 0 for Monday to 6 for Sunday. */
export const dayOfWeek = (day: string): number => (utc(day).getUTCDay() + 6) % 7

export const fullDay = format({ day: 'numeric', month: 'long', year: 'numeric' })

/** The local day of an instant, in the user's own time zone and not the browser's. */
export const dayIn = (instant: string, timeZone: string): string =>
  new Intl.DateTimeFormat('en-CA', { timeZone, year: 'numeric', month: '2-digit', day: '2-digit' }).format(new Date(instant))

/** Where the browser can't tell, or knows only the hours from UTC, London will do: the user can change it later. */
export const deviceTimeZone = (zone = new Intl.DateTimeFormat().resolvedOptions().timeZone): string =>
  zone === 'Etc/Unknown' || !/^[A-Z]/i.test(zone) ? 'Europe/London' : zone
