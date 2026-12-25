import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { type FormEvent, useState } from 'react'
import { alice } from '../../api/alice.ts'
import type { CurrentPlan, Me, PlanChange } from '../../api/types.ts'
import { Page } from '../../app/Page.tsx'
import { areasOf, focusChoices, type FocusId, focusIdOf } from '../../domain/focusAreas.ts'
import { queries } from '../../queries/queries.ts'
import { Button, ChoiceList, LinkButton, Loaded, PillarLabel, problemText, Status } from '../../ui/index.ts'
import './settings.css'

type Plan = CurrentPlan['plan']

const saved: Record<Plan, string> = {
  flexible: 'Saved. Your week follows this focus now. What you’ve already done stays.',
  calm: 'Saved. Your programme is ready when you are.',
  core_only: 'Saved. The daily check-in, SOS and help are still there, and you can choose a plan again at any time.',
}

const focusHints: Record<FocusId, string> = {
  move: 'More movement in your week, such as walks.',
  connect: 'Feeling closer to other people.',
  'move+connect': 'A bit of each.',
  calm: 'Room to breathe and unwind.',
}

function PlanForm({ current, calmOffered }: { current: CurrentPlan | null; calmOffered: boolean }) {
  const client = useQueryClient()
  const [plan, setPlan] = useState<Plan>(current?.plan ?? 'core_only')
  const [focus, setFocus] = useState<FocusId | null>(focusIdOf(current?.focusAreas ?? []))
  const [missing, setMissing] = useState(false)
  const save = useMutation({
    mutationFn: (change: PlanChange) => alice.changePlan(change),
    onSuccess: (answer) => {
      client.setQueryData(queries.allocation().queryKey, (before) => ({ offer: before?.offer ?? null, current: answer.current }))
      for (const query of [queries.allocation(), queries.week(), queries.programmes()]) void client.invalidateQueries({ queryKey: query.queryKey })
    },
  })
  const submit = (event: FormEvent) => {
    event.preventDefault()
    setMissing(plan === 'flexible' && focus === null)
    if (plan !== 'flexible') save.mutate({ plan })
    else if (focus !== null) save.mutate({ plan, focusAreas: areasOf(focus) })
  }
  const plans: { value: Plan; label: string; hint: string }[] = [
    { value: 'flexible', label: 'A flexible week', hint: 'A few activities each week, which you can swap or skip.' },
    ...(calmOffered || current?.plan === 'calm'
      ? [{ value: 'calm' as const, label: 'The Calm Programme', hint: 'Eight weeks of short sessions that build on each other.' }]
      : []),
    { value: 'core_only', label: 'No plan for now', hint: 'Only the daily check-in, SOS and help.' },
  ]
  return (
    <form className="form-stack" onSubmit={submit} noValidate>
      <ChoiceList
        legend="What suits you at the moment?"
        options={plans}
        value={plan}
        onChange={(chosen) => {
          setPlan(chosen)
          save.reset()
        }}
      />
      {plan === 'flexible' ? (
        <ChoiceList
          legend="What would you like to focus on?"
          hint="Every plan has some calm in it, whatever you choose."
          error={missing && focus === null ? 'Choose one to go on.' : null}
          options={focusChoices.map(({ id, areas }) => ({
            value: id,
            label: (
              <span className="focus-areas">
                {areas.map((area) => (
                  <PillarLabel key={area} pillar={area} />
                ))}
              </span>
            ),
            hint: focusHints[id],
          }))}
          value={focus}
          onChange={(chosen) => {
            setFocus(chosen)
            save.reset()
          }}
        />
      ) : null}
      {save.isError ? <Status tone="error">{problemText(save.error)}</Status> : null}
      {save.isSuccess ? (
        <Status tone="success">
          <p>{saved[save.data.current.plan]}</p>
        </Status>
      ) : null}
      <div className="row">
        <Button type="submit" busy={save.isPending}>
          {save.isPending ? 'Saving' : 'Save plan'}
        </Button>
        {save.isSuccess && save.data.current.plan === 'calm' ? (
          <LinkButton variant="secondary" to="/programme">
            Go to the programme
          </LinkButton>
        ) : null}
      </div>
    </form>
  )
}

const days = [1, 2, 3, 4, 5, 6, 7].map((value) => ({ value, label: value }))
const minutes = [15, 30, 45, 60, 75, 90, 105, 120].map((value) => ({ value, label: value }))

/** When a new time counts. The backend chooses the length of programme sessions afresh each time they are opened. */
const timeSaved: Record<Plan, string> = {
  flexible: 'Saved. This week stays as it is, and your next one is made for the new time.',
  calm: 'Saved. Your sessions, and how many you do in a week, fit the new time from now on. You can choose another number in the programme itself.',
  core_only: 'Saved. It counts as soon as you choose a plan.',
}

function TimeForm({ me: { profile }, plan }: { me: Me; plan: Plan }) {
  const client = useQueryClient()
  const [daysPerWeek, setDays] = useState(profile.daysPerWeek ?? 3)
  const [minutesPerDay, setMinutes] = useState(profile.minutesPerDay ?? 30)
  const save = useMutation({
    mutationFn: () => alice.saveProfile({ daysPerWeek, minutesPerDay }),
    onSuccess: (me) => {
      client.setQueryData(queries.me().queryKey, me)
      void client.invalidateQueries({ queryKey: queries.allocation().queryKey })
      void client.invalidateQueries({ queryKey: queries.programmes().queryKey })
    },
  })
  return (
    <form
      className="form-stack"
      noValidate
      onSubmit={(event) => {
        event.preventDefault()
        save.mutate()
      }}
    >
      <ChoiceList
        legend="How many days a week suit you?"
        layout="row"
        options={days}
        value={daysPerWeek}
        onChange={(chosen) => {
          setDays(chosen)
          save.reset()
        }}
      />
      <ChoiceList
        legend="How many minutes on one of those days?"
        layout="row"
        options={minutes}
        value={minutesPerDay}
        onChange={(chosen) => {
          setMinutes(chosen)
          save.reset()
        }}
      />
      {save.isError ? <Status tone="error">{problemText(save.error)}</Status> : null}
      {save.isSuccess ? (
        <Status tone="success">
          <p>{timeSaved[plan]}</p>
        </Status>
      ) : null}
      <div>
        <Button type="submit" busy={save.isPending}>
          {save.isPending ? 'Saving' : 'Save time'}
        </Button>
      </div>
    </form>
  )
}

export function PlanSettingsPage() {
  const me = useQuery(queries.me())
  const allocation = useQuery(queries.allocation())
  return (
    <Page title="Your plan">
      <div className="settings">
        <section className="stack" aria-labelledby="plan">
          <h2 id="plan">Plan and focus</h2>
          <Loaded query={allocation}>{({ current }) => <PlanForm current={current} calmOffered={me.data?.asks.willingToFollowPlan === true} />}</Loaded>
        </section>
        <section className="stack" aria-labelledby="time">
          <h2 id="time">Your time</h2>
          <Loaded query={me}>{(data) => <TimeForm me={data} plan={allocation.data?.current?.plan ?? 'core_only'} />}</Loaded>
        </section>
      </div>
    </Page>
  )
}
