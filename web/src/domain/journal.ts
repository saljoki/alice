import { longDay } from './dates.ts'

export type Entry = { prompt: string; text: string }

export const hasWords = (entries: readonly Entry[]): boolean => entries.some((entry) => entry.text.trim() !== '')

/** What the user copies or downloads. It never goes anywhere else (D-23, W-1). */
export const journalText = (title: string, day: string | undefined, entries: readonly Entry[]): string =>
  [
    day ? `${title}, ${longDay(day)}` : title,
    ...entries.filter((entry) => entry.text.trim() !== '').map((entry) => `${entry.prompt}\n${entry.text.trim()}`),
  ].join('\n\n')
