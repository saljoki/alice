import type { ReactNode } from 'react'
import type { Pillar, Slot } from '../api/types.ts'
import { dayOfWeek } from '../domain/dates.ts'
import './scene.css'

/**
 * The poster: a hill to walk up (Move), two hills that meet (Connect) and still water (Calm).
 * It fills whatever space its parent gives it. Decoration only.
 */
export function Landscape() {
  return (
    <svg className="landscape" viewBox="0 0 600 900" preserveAspectRatio="xMidYMid slice" aria-hidden="true">
      <path fill="var(--sky)" d="M-600-600h1800v2100H-600z" />
      <circle cx="446" cy="318" r="56" fill="var(--sun)" />
      <path className="scene-far" d="M-600 480C-300 440-160 462 0 476c90 8 150-52 250-34s130 36 220 6 380 10 730 0v500H-600z" />
      <path fill="var(--move)" d="M-600 660C-260 650-60 640 60 540S190 350 280 350s110 120 190 190 210 110 730 110v300H-600z" />
      <path
        className="scene-track"
        d="M178 672c18-74 146-76 140-142-5-50-66-54-52-114 6-25 12-42 12-66l5 1c2 26-1 42-6 66-11 52 58 58 68 110 16 82-102 84-108 145z"
      />
      <g className="scene-walker" transform="translate(291 468)">
        <circle cx="4" cy="-31" r="5.500" />
        <path d="M0-24c5-3 9 0 9 5l1 11c0 2-2 3-3 1l3 14c0 3-4 4-5 1L2-3l-5 9c-1 3-5 1-4-2l5-13z" />
      </g>
      <path fill="var(--connect)" d="M286 700c36-140 92-186 164-186s150 70 210 100 300 40 540 40v100H286z" />
      <path className="scene-near" d="M400 706c30-84 78-122 142-122s118 50 158 90 300 30 500 30v60H400z" />
      <path fill="var(--calm)" d="M-600 664c300-16 520 6 640 2s170-24 290-14 170 26 270 18 300-6 600 0v900H-600z" />
      <path className="scene-ripple" d="M54 706h150M250 726h64M118 752h92M372 716h132M428 746h70M300 776h148M40 796h70" />
      <path className="scene-bank" d="M-600 850C-300 800-140 826 20 822s240-26 372 2 380 6 808 10v700H-600z" />
    </svg>
  )
}

type Piece = { x: number; state: Slot['status'] }

/** One pillar's part of the week, drawn around x on a ground line at y = 300. */
const pieces: Record<Pillar, (piece: Piece) => ReactNode> = {
  move: ({ x, state }) => (
    <g transform={`translate(${x} 0)`}>
      <path className={`piece piece-move piece-${state}`} d="M-215 302C-120 296-90 96 6 96S120 292 225 302z" />
      {state === 'done' ? (
        <path className="scene-track" d="M-62 302c10-46 86-48 82-88-3-31-39-34-31-70 4-16 9-28 13-47l6 0c0 18-4 32-7 47-6 32 35 36 41 68 10 51-61 53-64 90z" />
      ) : null}
    </g>
  ),
  connect: ({ x, state }) => (
    <g transform={`translate(${x} 0)`}>
      <path className={`piece piece-connect piece-${state}`} d="M-210 302C-190 196-140 150-70 150S60 220 90 302z" />
      <path className={`piece piece-connect piece-near piece-${state}`} d="M-60 302C-40 222 10 186 74 186S186 236 210 302z" />
    </g>
  ),
  calm: ({ x, state }) => (
    <g transform={`translate(${x} 0)`}>
      <path className={`piece piece-calm piece-${state}`} d="M-230 302c10-40 50-52 100-46s70-14 130-10 70 16 120 8 96 6 110 48z" />
      {state === 'done' ? <path className="scene-ripple" d="M-120 274h86M-12 268h120M-60 290h70M70 288h64" /> : null}
    </g>
  ),
}

/** Water lies in front of the hills, whatever order the week is in. */
const depth: Record<Pillar, number> = { move: 0, connect: 1, calm: 2 }

type WeekSceneProps = { slots: readonly Slot[]; today: string }

/**
 * The week as a view: every activity is a part of the landscape, pale while it is planned and in full colour once
 * it is done. The sun moves from Monday on the left to Sunday on the right. No streaks and no targets (D-57).
 * Always show the same information in words next to it: this drawing is hidden from screen readers.
 */
export function WeekScene({ slots, today }: WeekSceneProps) {
  const width = 960
  const gap = Math.min(225, 620 / Math.max(slots.length, 1))
  const day = dayOfWeek(today)
  const parts = slots
    .map((slot, index) => ({ slot, pillar: slot.activity.pillars[0] ?? 'calm', x: width / 2 + gap * (index - (slots.length - 1) / 2) }))
    .toSorted((a, b) => depth[a.pillar] - depth[b.pillar])
  return (
    <svg className="week-scene" viewBox={`0 0 ${width} 300`} preserveAspectRatio="xMidYMax slice" aria-hidden="true">
      <path fill="var(--sky)" d="M-600-600h2160v1000H-600z" />
      {/* Within the middle that stays in view when a narrow card cuts off the sides. */}
      <circle cx={260 + day * 74} cy={84 - 34 * Math.sin((Math.PI * day) / 6)} r="30" fill="var(--sun)" />
      {parts.map(({ slot, pillar, x }) => (
        <g key={slot.id}>{pieces[pillar]({ x, state: slot.status })}</g>
      ))}
    </svg>
  )
}
