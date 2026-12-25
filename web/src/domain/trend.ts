export type Point = { index: number; value: number }

/** Unbroken runs of days with a check-in. A missed day is a gap, never a zero and never a line drawn across it. */
export function runsOf(values: readonly (number | null)[]): Point[][] {
  const runs: Point[][] = []
  let before: number | null = null
  for (const [index, value] of values.entries()) {
    if (value !== null) {
      if (before === null) runs.push([])
      runs.at(-1)!.push({ index, value })
    }
    before = value
  }
  return runs
}
