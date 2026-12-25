import { type CSSProperties, type KeyboardEvent, type ReactNode, useId } from 'react'
import { FieldError } from './fields.tsx'

type Props = {
  label: ReactNode
  hint?: ReactNode
  error?: string | null
  min?: number
  max?: number
  minLabel: string
  maxLabel: string
  /** Null until the user has touched it (D-60). There is never a preselected answer. */
  value: number | null
  onChange: (value: number) => void
  /** Called when a finger, mouse or key lets go: the moment to save. */
  onSettled?: (value: number) => void
}

const keysThatChoose = new Set(['ArrowLeft', 'ArrowRight', 'ArrowUp', 'ArrowDown', 'Enter', ' '])

/**
 * A real range input lies invisibly on top of the drawing, so touch, mouse, keyboard and screen readers all work
 * the way the platform does it. A range input always has a value, so until it is touched the text says otherwise.
 */
export function Slider({ label, hint, error, min = 0, max = 10, minLabel, maxLabel, value, onChange, onSettled }: Props) {
  const id = useId()
  const middle = Math.round((min + max) / 2)
  const steps = Array.from({ length: max - min + 1 }, (_, index) => min + index)

  const change = (next: number) => {
    if (next !== value) onChange(next)
  }
  // The first key press only chooses the middle. After that, the browser moves it.
  const chooseByKey = (event: KeyboardEvent<HTMLInputElement>) => {
    if (value !== null || !keysThatChoose.has(event.key)) return
    event.preventDefault()
    change(middle)
  }

  return (
    <div className="slider field" style={{ '--part': value === null ? 0 : (value - min) / (max - min) } as CSSProperties}>
      <label className="field-label" htmlFor={id}>
        {label}
      </label>
      {hint ? (
        <span className="field-hint" id={`${id}-hint`}>
          {hint}
        </span>
      ) : null}
      {error ? <FieldError id={`${id}-error`}>{error}</FieldError> : null}
      <div className="slider-control">
        <input
          type="range"
          id={id}
          min={min}
          max={max}
          step={1}
          value={value ?? middle}
          aria-valuetext={value === null ? 'Not answered yet' : `${value} of ${max}`}
          aria-describedby={[hint ? `${id}-hint` : '', error ? `${id}-error` : '', `${id}-ends`].filter(Boolean).join(' ')}
          onChange={(event) => change(event.target.valueAsNumber)}
          onKeyDown={chooseByKey}
          // Tapping exactly on the middle changes nothing for the browser, but it is an answer.
          onClick={(event) => change(event.currentTarget.valueAsNumber)}
          onPointerUp={(event) => onSettled?.(event.currentTarget.valueAsNumber)}
          onKeyUp={(event) => {
            if (value !== null && event.key !== 'Tab') onSettled?.(event.currentTarget.valueAsNumber)
          }}
        />
        <div className="slider-track" aria-hidden="true">
          {steps.map((step) => (
            <i key={step} />
          ))}
        </div>
        {value === null ? null : (
          <>
            <div className="slider-fill" aria-hidden="true" />
            <div className="slider-thumb" aria-hidden="true">
              {value}
            </div>
          </>
        )}
      </div>
      <div className="slider-ends" id={`${id}-ends`}>
        <span>
          <span className="visually-hidden">{min} is </span>
          {minLabel}
        </span>
        <span>
          <span className="visually-hidden">{max} is </span>
          {maxLabel}
        </span>
      </div>
    </div>
  )
}
