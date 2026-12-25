import type { RhythmStep } from '../api/types.ts'

export type Phase = RhythmStep & {
  /** Seconds from the start of the round. */
  startsAt: number
  /** How full the lungs are at the start and at the end, from 0 to 1. */
  from: number
  to: number
}

const secondsOf = (steps: readonly RhythmStep[]) => steps.reduce((sum, step) => sum + step.seconds, 0)

/** The contract only has words, so the words decide: "Hold" keeps the breath, "out" lets it go, all others fill up. */
const isHold = (step: RhythmStep) => /\bhold\b/i.test(step.label)
const isOut = (step: RhythmStep) => /\bout\b/i.test(step.label)

export function phasesOf(rhythm: readonly RhythmStep[]): Phase[] {
  const inhale = secondsOf(rhythm.filter((step) => !isHold(step) && !isOut(step)))
  const phases: Phase[] = []
  let startsAt = 0
  let level = 0
  for (const step of rhythm) {
    const to = isHold(step) ? level : isOut(step) ? 0 : Math.min(1, level + step.seconds / inhale)
    phases.push({ ...step, startsAt, from: level, to })
    startsAt += step.seconds
    level = to
  }
  return phases
}

/** Whole rounds only, so that nobody is stopped halfway through a breath. */
export function rhythmSeconds(rhythm: readonly RhythmStep[], minutes: number): number {
  const round = secondsOf(rhythm)
  return round === 0 ? 0 : Math.ceil((minutes * 60) / round) * round
}

export type Breath = { index: number; label: string; secondsLeft: number; level: number }

export function breathAt(phases: readonly Phase[], seconds: number): Breath | null {
  const last = phases.at(-1)
  if (!last) return null
  const inRound = seconds % (last.startsAt + last.seconds)
  const index = phases.findLastIndex((phase) => phase.startsAt <= inRound)
  const phase = phases[index]!
  const passed = inRound - phase.startsAt
  const eased = (1 - Math.cos((Math.PI * passed) / phase.seconds)) / 2
  return {
    index,
    label: phase.label,
    secondsLeft: Math.ceil(phase.seconds - passed),
    level: phase.from + (phase.to - phase.from) * eased,
  }
}
