import { useState } from 'react'
import type { Pillar, Slot } from '../api/types.ts'
import { Button, Card, Checkbox, ChoiceList, Dialog, Failed, Landscape, PillarLabel, Progress, SelectField, Slider, Status, TextArea, TextField, WeekScene } from '../ui/index.ts'
import { useShowHelp } from './controls.tsx'
import { Page } from './Page.tsx'

const slot = (position: number, pillar: Pillar, status: Slot['status']): Slot => ({
  id: String(position),
  position,
  status,
  rating: null,
  activity: { id: 'X', name: 'Example', pillars: [pillar], kind: 'guided', minutes: 10, summary: '' },
})

/** Every component in its states. Look here before building something new. */
export default function KitPage() {
  const [choice, setChoice] = useState<string | null>('b')
  const [number, setNumber] = useState<number | null>(null)
  const [areas, setAreas] = useState<string[]>(['move'])
  const [agreed, setAgreed] = useState(false)
  const [stress, setStress] = useState<number | null>(null)
  const [mood, setMood] = useState<number | null>(7)
  const [asking, setAsking] = useState(false)
  const showHelp = useShowHelp()
  return (
    <Page title="Components">
      <section className="stack">
        <h2>Buttons</h2>
        <div className="row">
          <Button>Save changes</Button>
          <Button variant="secondary">Choose another</Button>
          <Button variant="quiet">Skip this one</Button>
          <Button variant="danger">Delete my account</Button>
          <Button busy>Saving</Button>
        </div>
      </section>
      <section className="stack">
        <h2>Fields</h2>
        <TextField label="Email" type="email" hint="We send a code to this address." autoComplete="email" />
        <TextField label="Code" width="code" inputMode="numeric" defaultValue="12345" error="Enter all 6 numbers of the code." />
        <TextField label="Year of birth" width="short" inputMode="numeric" />
        <SelectField label="Time on a day" defaultValue="30">
          <option value="15">15 minutes</option>
          <option value="30">30 minutes</option>
        </SelectField>
        <TextArea label="Your notes" hint="These stay on this device." />
        <Checkbox label="Use of my health information" hint="I can change my mind at any time in settings." checked={agreed} onChange={setAgreed} />
      </section>
      <section className="stack">
        <h2>Choices</h2>
        <ChoiceList
          legend="Which one fits best?"
          options={[
            { value: 'a', label: 'Not at all' },
            { value: 'b', label: 'Now and then', hint: 'About once a week' },
            { value: 'c', label: 'Most days' },
          ]}
          value={choice}
          onChange={setChoice}
        />
        <ChoiceList
          layout="row"
          legend="On how many days?"
          options={[1, 2, 3, 4, 5, 6, 7].map((value) => ({ value, label: value }))}
          value={number}
          onChange={setNumber}
        />
        <ChoiceList
          multiple
          legend="What would you like to focus on?"
          options={(['move', 'connect', 'calm'] as const).map((value) => ({ value, label: <PillarLabel pillar={value} /> }))}
          value={areas}
          onChange={setAreas}
        />
      </section>
      <section className="stack">
        <h2>Slider and progress</h2>
        <Slider label="Stress" hint="Tap or slide to answer." minLabel="None at all" maxLabel="Very high" value={stress} onChange={setStress} />
        <Slider label="Mood" minLabel="Very low" maxLabel="Very good" value={mood} onChange={setMood} />
        <Progress done={12} total={36} label="12 of 36 questions" />
      </section>
      <section className="stack">
        <h2>Messages</h2>
        <Status>You can change this today until midnight.</Status>
        <Status tone="success">Saved.</Status>
        <Status tone="draft">This wording still needs approval.</Status>
        <Failed error={null} onRetry={() => undefined} />
        <Card tone="help">
          <h3>Things have been hard lately</h3>
          <p>There are people you can talk to at any time.</p>
        </Card>
        <div className="row">
          <Button variant="secondary" onClick={() => setAsking(true)}>
            Open a dialog
          </Button>
          <Button variant="secondary" onClick={() => void showHelp({ over: '/plan' })}>
            Act on a safety notice
          </Button>
        </div>
        {asking ? (
          <Dialog
            title="Stop this activity?"
            onClose={() => setAsking(false)}
            actions={
              <>
                <Button onClick={() => setAsking(false)}>Keep going</Button>
                <Button variant="secondary" onClick={() => setAsking(false)}>
                  Stop
                </Button>
              </>
            }
          >
            <p>It stays in your week, so you can come back to it.</p>
          </Dialog>
        ) : null}
      </section>
      <section className="stack">
        <h2>Pillars and scenes</h2>
        <div className="row">
          <PillarLabel pillar="move" size={48} />
          <PillarLabel pillar="connect" size={48} />
          <PillarLabel pillar="calm" size={48} />
        </div>
        <div style={{ height: '12rem' }}>
          <WeekScene slots={[slot(1, 'move', 'planned'), slot(2, 'connect', 'planned'), slot(3, 'calm', 'planned')]} today="2026-01-05" />
        </div>
        <div style={{ height: '12rem' }}>
          <WeekScene slots={[slot(1, 'move', 'done'), slot(2, 'calm', 'done'), slot(3, 'move', 'skipped')]} today="2026-01-08" />
        </div>
        <div style={{ height: '12rem' }}>
          <WeekScene slots={[slot(1, 'move', 'done'), slot(2, 'connect', 'done'), slot(3, 'calm', 'done')]} today="2026-01-11" />
        </div>
        <div style={{ height: '16rem' }}>
          <Landscape />
        </div>
      </section>
    </Page>
  )
}
