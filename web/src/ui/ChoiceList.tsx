import { type ReactNode, useId } from 'react'
import { FieldError } from './fields.tsx'

export type ChoiceOption<V extends string | number> = { value: V; label: ReactNode; hint?: ReactNode }

type Props<V extends string | number> = {
  /** The question. Pass `legendHidden` when the screen's heading already asks it. */
  legend: ReactNode
  legendHidden?: boolean
  hint?: ReactNode
  error?: string | null
  options: readonly ChoiceOption<V>[]
  /** `row` for short answers such as numbers or yes and no. */
  layout?: 'stack' | 'row'
  value: V | null
  onChange: (value: V) => void
}

/** A group of real radio buttons. */
export function ChoiceList<V extends string | number>({ legend, legendHidden = false, hint, error, options, layout = 'stack', value, onChange }: Props<V>) {
  const id = useId()
  const describedBy = [hint ? `${id}-hint` : '', error ? `${id}-error` : ''].filter(Boolean).join(' ') || undefined

  return (
    <fieldset className="field" aria-describedby={describedBy}>
      <legend className={legendHidden ? 'visually-hidden' : 'field-label'}>{legend}</legend>
      {hint ? (
        <span className="field-hint" id={`${id}-hint`}>
          {hint}
        </span>
      ) : null}
      {error ? <FieldError id={`${id}-error`}>{error}</FieldError> : null}
      <div className={`choices${layout === 'row' ? ' choices-row' : ''}`}>
        {options.map((option) => (
          <label className="choice" key={option.value}>
            <input
              type="radio"
              name={id}
              value={option.value}
              checked={option.value === value}
              onChange={() => onChange(option.value)}
            />
            <span className="choice-text">
              <span>{option.label}</span>
              {option.hint ? <span className="field-hint">{option.hint}</span> : null}
            </span>
          </label>
        ))}
      </div>
    </fieldset>
  )
}
