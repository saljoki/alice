import type { ProgrammeProgress } from '../../api/types.ts'

/**
 * The programme as a way across still water: one stone for each week, pale until its turn comes.
 * Decoration only. The same is always there in words.
 */
export function SteppingStones({ weeks, currentWeek }: Pick<ProgrammeProgress, 'weeks' | 'currentWeek'>) {
  const stones = weeks.map((week, index) => {
    const part = weeks.length > 1 ? index / (weeks.length - 1) : 0
    return {
      week,
      x: 160 + 640 * part,
      y: 244 - 110 * part + 24 * Math.sin(part * Math.PI * 2),
      width: 38 - 16 * part,
    }
  })
  return (
    <svg className="stones" viewBox="0 0 960 300" preserveAspectRatio="xMidYMax slice" aria-hidden="true">
      <path fill="var(--sky)" d="M-600-600h1920v1000H-600z" />
      <circle cx="742" cy="50" r="26" fill="var(--sun)" />
      <path className="scene-far" d="M-600 112C-300 70-80 96 100 92s190-36 322-20 160 26 264 4 170-24 254-12 300 38 620 48v120H-600z" />
      <path fill="var(--calm)" d="M-600 108c260-8 420 4 640 0s300-6 420 0 260 2 860 0v400H-600z" />
      <path className="scene-ripple" d="M40 150h96M236 136h60M420 262h118M650 282h76M760 220h92M44 262h60M470 132h54M884 160h60M268 288h70" />
      {stones.map(({ week, x, y, width }) => (
        <g key={week.number}>
          {week.number === currentWeek && week.state !== 'done' ? <ellipse className="stone-ring" cx={x} cy={y} rx={width + 9} ry={width * 0.42 + 8} /> : null}
          <ellipse className={`stone stone-${week.state}`} cx={x} cy={y} rx={width} ry={width * 0.42} />
        </g>
      ))}
    </svg>
  )
}
