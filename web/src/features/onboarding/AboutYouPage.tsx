import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { type FormEvent, useState } from 'react'
import { useNavigate } from 'react-router'
import { alice } from '../../api/alice.ts'
import { hasCode } from '../../api/client.ts'
import type { Me, Sex } from '../../api/types.ts'
import { Page } from '../../app/Page.tsx'
import { emptyBody, type Entered, readBody, type Units } from '../../domain/body.ts'
import { queries } from '../../queries/queries.ts'
import { Button, ChoiceList, Loaded, problemText, Status, TextField } from '../../ui/index.ts'
import { ChangedYourMind } from '../settings/ChangedYourMind.tsx'
import { useFocusOnError } from './useFocusOnError.ts'
import './onboarding.css'

const sexes: { value: Sex; label: string }[] = [
  { value: 'female', label: 'Female' },
  { value: 'male', label: 'Male' },
  { value: 'intersex', label: 'Intersex' },
  { value: 'prefer_not_to_say', label: 'I’d rather not say' },
]
const days = [1, 2, 3, 4, 5, 6, 7].map((value) => ({ value, label: value }))
const minutes = [15, 30, 45, 60, 75, 90, 105, 120].map((value) => ({ value, label: value }))

type BodyProps = { entered: Entered; onChange: (entered: Entered) => void; known: boolean; problem: 'height' | 'weight' | null }

function BodyFields({ entered, onChange, known, problem }: BodyProps) {
  const field = (name: Exclude<keyof Entered, 'units'>, label: string, wrong = false) => (
    <TextField
      label={label}
      width="short"
      inputMode="decimal"
      autoComplete="off"
      maxLength={5}
      value={entered[name]}
      error={wrong ? 'Check this number.' : null}
      onChange={(event) => onChange({ ...entered, [name]: event.target.value })}
    />
  )
  const metric = entered.units === 'metric'
  return (
    <fieldset className="field body-fields">
      <legend className="field-label">Your height and weight (optional)</legend>
      <span className="field-hint">
        {known
          ? 'You gave these before. Leave them empty to keep it that way.'
          : 'They help Alice choose a comfortable pace. Alice works out one number from them, and doesn’t keep the height and weight.'}
      </span>
      <ChoiceList<Units>
        legend="Units"
        legendHidden
        layout="row"
        options={[
          { value: 'metric', label: 'cm and kg' },
          { value: 'imperial', label: 'Feet and stone' },
        ]}
        value={entered.units}
        onChange={(units) => onChange({ ...emptyBody, units })}
      />
      <div className="body-inputs">
        {metric ? (
          <>
            {field('cm', 'Height in cm', problem === 'height')}
            {field('kg', 'Weight in kg', problem === 'weight')}
          </>
        ) : (
          <>
            {field('feet', 'Feet', problem === 'height')}
            {field('inches', 'Inches')}
            {field('stone', 'Stone', problem === 'weight')}
            {field('pounds', 'Pounds')}
          </>
        )}
      </div>
    </fieldset>
  )
}

function AboutYouForm({ me: { profile, asks } }: { me: Me }) {
  const client = useQueryClient()
  const navigate = useNavigate()
  const [sex, setSex] = useState<Sex | null>(profile.sex)
  const [daysPerWeek, setDaysPerWeek] = useState(profile.daysPerWeek)
  const [minutesPerDay, setMinutesPerDay] = useState(profile.minutesPerDay)
  const [willing, setWilling] = useState(profile.willingToFollowPlan)
  const [body, setBody] = useState(emptyBody)
  const [attempt, setAttempt] = useState(0)
  const form = useFocusOnError<HTMLFormElement>(attempt)
  const measured = asks.bodyMeasurements ? readBody(body) : { body: null, problem: null }

  const save = useMutation({
    mutationFn: alice.saveProfile,
    onSuccess: async (me) => {
      client.setQueryData(queries.me().queryKey, me)
      // The gate knows what comes next: the questions the first time, Home later.
      await navigate('/')
    },
  })
  const submit = (event: FormEvent) => {
    event.preventDefault()
    if (daysPerWeek === null || minutesPerDay === null || (asks.willingToFollowPlan && willing === null) || measured.problem) {
      return setAttempt(attempt + 1)
    }
    save.mutate({
      ...(sex ? { sex } : {}),
      daysPerWeek,
      minutesPerDay,
      ...(asks.willingToFollowPlan && willing !== null ? { willingToFollowPlan: willing } : {}),
      ...measured.body,
    })
  }
  const missing = (value: unknown) => (attempt > 0 && value === null ? 'Choose one to go on.' : null)

  return (
    <form ref={form} className="form-stack" onSubmit={submit} noValidate>
      <ChoiceList
        legend="How many days a week suit you?"
        hint="You can change this at any time."
        layout="row"
        options={days}
        value={daysPerWeek}
        onChange={setDaysPerWeek}
        error={missing(daysPerWeek)}
      />
      <ChoiceList
        legend="How many minutes on one of those days?"
        layout="row"
        options={minutes}
        value={minutesPerDay}
        onChange={setMinutesPerDay}
        error={missing(minutesPerDay)}
      />
      {asks.willingToFollowPlan ? (
        <ChoiceList
          legend="Would you like to follow a set programme for eight weeks?"
          options={[
            { value: 'yes', label: 'Yes, that would suit me' },
            { value: 'no', label: 'No, I’d rather keep it flexible' },
          ]}
          value={willing === null ? null : willing ? 'yes' : 'no'}
          onChange={(value) => setWilling(value === 'yes')}
          error={missing(willing)}
        />
      ) : null}
      {asks.bodyMeasurements ? (
        <BodyFields entered={body} onChange={setBody} known={profile.hasBmi} problem={attempt > 0 ? measured.problem : null} />
      ) : null}
      <ChoiceList
        legend="What is your sex? (optional)"
        hint="It doesn’t change your plan. It helps us check that Alice works well for everyone."
        options={sexes}
        value={sex}
        onChange={setSex}
      />
      {save.isError ? (
        <Status tone="error">
          {hasCode(save.error, 'offline') ? problemText(save.error) : 'We couldn’t save this just now. Try again in a moment.'}
        </Status>
      ) : null}
      <div>
        <Button type="submit" busy={save.isPending}>
          {save.isPending ? 'Saving' : 'Continue'}
        </Button>
      </div>
    </form>
  )
}

export function AboutYouPage() {
  const me = useQuery(queries.me())
  return (
    <Page title="Time for yourself">
      <Loaded query={me}>{(data) => <AboutYouForm me={data} />}</Loaded>
      <ChangedYourMind />
    </Page>
  )
}
