import type { ActivitySummary } from '../../api/types.ts'
import { WeekScene } from '../../ui/index.ts'

/** The activity's own part of the landscape, in full colour. Decoration only. */
export function ActivityPicture({ activity, today }: { activity: ActivitySummary; today: string }) {
  return (
    <div className="activity-picture">
      {activity.pillars[0] === 'calm' ? (
        <svg viewBox="0 0 400 130" preserveAspectRatio="xMidYMid slice" aria-hidden="true">
          <path fill="var(--sky)" d="M-200-200h800v600H-200z" />
          <circle cx="256" cy="54" r="24" fill="var(--sun)" />
          <path className="scene-far" d="M-200 90C-100 66-50 78 10 74c50-4 60-24 104-22 40 2 52 22 100 24s90-14 140-12 120 20 246 20v60H-200z" />
          <path fill="var(--calm)" d="M-200 82c150-6 260 3 340 1s120-9 200-5 160 5 260 0v260H-200z" />
          <path className="scene-ripple" strokeWidth="4" d="M96 98h44M226 95h62M150 111h70M292 113h42" />
        </svg>
      ) : (
        <WeekScene slots={[{ id: activity.id, position: 1, status: 'done', rating: null, activity }]} today={today} />
      )}
    </div>
  )
}
