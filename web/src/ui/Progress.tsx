import { useId } from 'react'

/** Says in words how far along someone is, for example "12 of 36 questions". Never a percentage and never a score. */
export function Progress({ done, total, label }: { done: number; total: number; label: string }) {
  const id = useId()
  return (
    <div className="progress">
      <span className="small" id={id}>
        {label}
      </span>
      <div
        className="progress-bar"
        role="progressbar"
        aria-labelledby={id}
        aria-valuemin={0}
        aria-valuemax={total}
        aria-valuenow={done}
        aria-valuetext={label}
      >
        <div style={{ width: `${total === 0 ? 0 : (100 * done) / total}%` }} />
      </div>
    </div>
  )
}
