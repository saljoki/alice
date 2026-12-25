import { type InputHTMLAttributes, type ReactNode, type SelectHTMLAttributes, type TextareaHTMLAttributes, useId } from 'react'
import { ProblemIcon } from './icons.tsx'

type FieldProps = { label: ReactNode; hint?: ReactNode; error?: string | null }

const describedBy = (id: string, hint: unknown, error: unknown) =>
  [hint ? `${id}-hint` : '', error ? `${id}-error` : ''].filter(Boolean).join(' ') || undefined

/** Announced when it appears: the focus may already be in the field, and then it doesn't move there. */
export const FieldError = ({ id, children }: { id?: string; children: ReactNode }) => (
  <span className="field-error" id={id} role="alert">
    <ProblemIcon size={18} />
    <span>{children}</span>
  </span>
)

function Labelled({ id, label, hint, error, children }: FieldProps & { id: string; children: ReactNode }) {
  return (
    <div className="field">
      <label className="field-label" htmlFor={id}>
        {label}
      </label>
      {hint ? (
        <span className="field-hint" id={`${id}-hint`}>
          {hint}
        </span>
      ) : null}
      {error ? <FieldError id={`${id}-error`}>{error}</FieldError> : null}
      {children}
    </div>
  )
}

type TextFieldProps = FieldProps & Omit<InputHTMLAttributes<HTMLInputElement>, 'className' | 'id'> & { size?: never; width?: 'full' | 'short' | 'code' }

export function TextField({ label, hint, error, width = 'full', ...input }: TextFieldProps) {
  const id = useId()
  return (
    <Labelled id={id} label={label} hint={hint} error={error}>
      <input
        type="text"
        {...input}
        id={id}
        className={`input${width === 'full' ? '' : ` input-${width}`}`}
        aria-invalid={error ? true : undefined}
        aria-describedby={describedBy(id, hint, error)}
      />
    </Labelled>
  )
}

export function TextArea({ label, hint, error, ...input }: FieldProps & Omit<TextareaHTMLAttributes<HTMLTextAreaElement>, 'className' | 'id'>) {
  const id = useId()
  return (
    <Labelled id={id} label={label} hint={hint} error={error}>
      <textarea
        {...input}
        id={id}
        className="input"
        aria-invalid={error ? true : undefined}
        aria-describedby={describedBy(id, hint, error)}
      />
    </Labelled>
  )
}

export function SelectField({ label, hint, error, children, ...input }: FieldProps & Omit<SelectHTMLAttributes<HTMLSelectElement>, 'className' | 'id'>) {
  const id = useId()
  return (
    <Labelled id={id} label={label} hint={hint} error={error}>
      <select
        {...input}
        id={id}
        className="input"
        aria-invalid={error ? true : undefined}
        aria-describedby={describedBy(id, hint, error)}
      >
        {children}
      </select>
    </Labelled>
  )
}

type CheckboxProps = { label: ReactNode; hint?: ReactNode; checked: boolean; onChange: (checked: boolean) => void; error?: string | null }

/** One yes or no. Never ticked for the user: consent has to be given (D-32). */
export function Checkbox({ label, hint, checked, onChange, error }: CheckboxProps) {
  const id = useId()
  return (
    <div className="field">
      {error ? <FieldError id={`${id}-error`}>{error}</FieldError> : null}
      <div className="choice">
        <input
          type="checkbox"
          id={id}
          checked={checked}
          onChange={(event) => onChange(event.target.checked)}
          aria-invalid={error ? true : undefined}
          aria-describedby={describedBy(id, hint, error)}
        />
        <div className="choice-text">
          <label className="field-label" htmlFor={id}>
            {label}
          </label>
          {hint ? (
            <span className="field-hint" id={`${id}-hint`}>
              {hint}
            </span>
          ) : null}
        </div>
      </div>
    </div>
  )
}
