import { type ReactNode, useId } from 'react'
import { FieldError } from './fields.tsx'

export type ChoiceOption<V extends string | number> = { value: V; label: ReactNode; hint?: ReactNode }

type Shared<V extends string | number> = {
  /** The question. Pass `legendHidden` when the screen's heading already asks it. */
  legend: ReactNode
  legendHidden?: boolean
  hint?: ReactNode
  error?: string | null
  options: readonly ChoiceOption<V>[]
  /** `row` for short answers such as numbers or yes and no. */
  layout?: 'stack' | 'row'
}

type Props<V extends string | number> = Shared<V> &
  (
    | { multiple?: false; value: V | null; onChange: (value: V) => void }
    | { multiple: true; value: readonly V[]; onChange: (value: V[]) => void }
  )

/** A group of real radio buttons, or checkboxes with `multiple`. */
export function ChoiceList<V extends string | number>(props: Props<V>) {
  const { legend, legendHidden = false, hint, error, options, layout = 'stack' } = props
  const id = useId()
  const selected = (value: V) => (props.multiple ? props.value.includes(value) : props.value === value)
  const choose = (value: V) => {
    if (!props.multiple) props.onChange(value)
    else if (props.value.includes(value)) props.onChange(props.value.filter((other) => other !== value))
    else props.onChange([...props.value, value])
  }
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
              type={props.multiple ? 'checkbox' : 'radio'}
              name={id}
              value={option.value}
              checked={selected(option.value)}
              onChange={() => choose(option.value)}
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
