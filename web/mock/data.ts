import type {
  ActivitySession, ActivitySummary, AddOnArea, LifeArea, Pillar, ProgrammePart, ProgrammeProgress, ProgrammeSession,
  ProgrammeSessionDetail, RhythmStep, Scale, Sos,
} from '../src/api/types.ts'
import { sosFallback } from '../src/domain/sosFallback.ts'

/** Invented examples. No question here is, or is close to, one of a real questionnaire. */

type Blueprint = { title: string; items: number; instruction: string; recall: string | null; scale: Scale; topic: string }

const agreement: Scale = {
  type: 'choice',
  options: ['Not at all', 'A little', 'Somewhat', 'Mostly', 'Completely'].map((label, value) => ({ value, label })),
}
const four: Scale = {
  type: 'choice',
  options: ['Option A', 'Option B', 'Option C', 'Option D'].map((label, index) => ({ value: index + 1, label })),
}
const six: Scale = {
  type: 'choice',
  options: ['Option A', 'Option B', 'Option C', 'Option D', 'Option E', 'Option F'].map((label, index) => ({
    value: index + 1,
    label,
  })),
}

export const questionnaires: Record<string, Blueprint> = {
  active_days: {
    title: 'Being active',
    items: 1,
    instruction: 'Choose the number that fits best.',
    recall: 'The past week',
    scale: { type: 'choice', options: Array.from({ length: 8 }, (_, value) => ({ value, label: String(value) })) },
    topic: 'active days',
  },
  fitness: {
    title: 'How fit you feel',
    items: 1,
    instruction: 'There is no right answer. Go with your first thought.',
    recall: null,
    scale: { type: 'slider', min: 1, max: 7, minLabel: 'Not fit at all', maxLabel: 'Very fit' },
    topic: 'fitness',
  },
  loneliness: { title: 'Contact with others', items: 3, instruction: 'Choose what fits best.', recall: null, scale: agreement, topic: 'contact with others' },
  pss10: { title: 'The past month', items: 10, instruction: 'Choose what fits best.', recall: 'The past month', scale: agreement, topic: 'the past month' },
  sticsa_state: { title: 'Right now', items: 21, instruction: 'Choose what fits how you feel at this moment.', recall: 'Right now', scale: four, topic: 'this moment' },
  sticsa_trait: { title: 'In general', items: 21, instruction: 'Choose what fits how you usually feel.', recall: 'In general', scale: four, topic: 'how things usually are' },
  mini_ipip: { title: 'What you are like', items: 20, instruction: 'Choose what fits you best.', recall: null, scale: agreement, topic: 'what you are like' },
  ryff42: { title: 'Life as a whole', items: 42, instruction: 'Choose what fits you best.', recall: null, scale: six, topic: 'life as a whole' },
  safety_question: { title: 'One last question', items: 1, instruction: 'Your answer helps Alice point you to the right support.', recall: 'The past two weeks', scale: { type: 'yes_no' }, topic: '' },
}

/** The spec's own draft wording (section 7.1), which belongs to Alice. */
const safetyItem =
  'In the past two weeks, have you had thoughts of harming yourself, or that you’d be better off not here?'

export const itemsOf = (id: string): { id: string; text: string }[] => {
  const blueprint = questionnaires[id]
  if (!blueprint) return []
  return Array.from({ length: blueprint.items }, (_, index) => ({
    id: `${id}_${index + 1}`,
    text: id === 'safety_question' ? safetyItem : `Example statement ${index + 1} about ${blueprint.topic}`,
  }))
}

export const occasions = {
  onboarding: ['active_days', 'fitness', 'loneliness', 'pss10', 'sticsa_state', 'sticsa_trait', 'mini_ipip', 'ryff42', 'safety_question'],
  week_4: ['pss10', 'sticsa_state', 'active_days', 'loneliness', 'fitness'],
  week_8: ['pss10', 'sticsa_state', 'active_days', 'loneliness', 'fitness', 'ryff42'],
  monthly: ['pss10'],
}

const activity = (
  id: string,
  name: string,
  pillars: Pillar[],
  kind: ActivitySummary['kind'],
  minutes: number,
  summary: string,
): ActivitySummary => ({ id, name, pillars, kind, minutes, summary })

export const activities: ActivitySummary[] = [
  activity('MOV-05', 'Just walk', ['move'], 'away', 15, 'Walk for as long as you like. Any movement counts.'),
  activity('CAL-01', 'Breathing meditation', ['calm'], 'guided', 10, 'Follow your breath, and come back to it when your mind wanders.'),
  activity('CAL-02', 'Loving-kindness meditation', ['connect'], 'guided', 10, 'Send a few kind wishes to yourself and to someone else.'),
  activity('CAL-05', 'Cyclic sighing', ['calm'], 'breathing', 5, 'Two breaths in, one long breath out.'),
  activity('CAL-06', 'Walking meditation', ['calm', 'move'], 'guided', 10, 'Walk slowly and notice each step.'),
  activity('CAL-07', 'Noticing nature', ['calm'], 'away', 10, 'Spend ten minutes somewhere green and look around you.'),
  activity('CAL-09', 'Gratitude journalling', ['calm', 'connect'], 'journal', 10, 'Write down three things you were glad of today.'),
  activity('CAL-12', 'How attention wanders', ['calm'], 'learn', 5, 'A short read about why minds drift off, and why that is fine.'),
]

export const activityById = (id: string): ActivitySummary => activities.find((one) => one.id === id) ?? activities[0]!

const sighing: RhythmStep[] = [
  { kind: 'in', label: 'Breathe in', seconds: 3 },
  { kind: 'in', label: 'And a little more', seconds: 1 },
  { kind: 'out', label: 'Long breath out', seconds: 6 },
]

export const sessionOf = (one: ActivitySummary): Omit<ActivitySession, 'slotId'> => ({
  activity: one,
  version: { id: `${one.id}-${one.minutes}`, minutes: one.minutes, eyesOpen: one.kind === 'away' },
  steps:
    one.kind === 'journal'
      ? ['Find somewhere quiet to write.', 'Write whatever comes to mind. Nobody else reads it.']
      : one.kind === 'away'
        ? ['Put on comfortable shoes.', 'Go at a pace that feels easy.', 'Turn back whenever you like.']
        : one.kind === 'learn'
          ? ['Minds drift. They plan, remember and invent things, mostly without asking first.', 'Noticing that yours has drifted is the moment you are back. Nothing else is needed.', 'You can try it now. Look at one thing near you, and see how long it takes until a thought turns up.']
        : ['Sit or stand in a way that feels steady.', 'Notice your breath without changing it.', 'When your mind wanders, gently come back.'],
  prompts: one.kind === 'journal' ? ['What went well today, however small?', 'What helped it go well?'] : [],
  rhythm: one.kind === 'breathing' ? sighing : [],
  audioUrl: null,
  disclaimer: one.pillars.includes('move') ? 'Go at your own pace, and stop if something hurts.' : null,
  draftContent: true,
})

/** Another suggestion than the one that comes with the app, so that a test can tell them apart. */
export const sos: Sos = { ...sosFallback, suggested: 'SOS-01' }

export const addOnAreas: AddOnArea[] = [
  { area: 'money', title: 'Money worries', description: 'Eight short sessions to take some of the weight off money worries, with free places to turn to.' },
  { area: 'work', title: 'Work and job security', description: 'Eight short sessions to help you worry less about work and switch off from it.' },
]

/** Three core sessions and two optional ones a week. */
const calmWeeks: [theme: string, titles: string[]][] = [
  ['Being present', ['Welcome: what mindfulness is', 'Body scan 1', 'The breath as an anchor', 'Body scan 2', 'Everyday mindfulness']],
  ['Perception and responding', ['How we see things', 'Sitting with the breath', 'Noticing pleasant moments', 'Everyday mindfulness 2', 'Noticing nature']],
  ['Being present in the body', ['Mindful movement', 'Sitting with breath and body', 'Noticing unpleasant moments', 'Body scan 3', 'Walking meditation']],
  ['Stress and reactivity', ['How stress works, and a few questions', 'Sitting with breath, body and sounds', 'Breathing through stress', 'Mindful movement 2', 'Walking meditation or just walk']],
  ['Responding, not reacting', ['Sitting with thoughts and feelings', 'Pausing in daily life', 'Body scan or movement', 'Mountain meditation or sounds', 'Journalling']],
  ['Stress and communication', ['Communication under stress', 'Loving-kindness', 'Open awareness', 'A practice of your own pace', 'Extended practice']],
  ['Taking care of yourself', ['Kindness to yourself', 'Your own practice', 'Outside and present', 'Journalling 2', 'Mindful movement 3']],
  ['Keeping it going', ['Body scan, lightly guided', 'Sitting with less guidance', 'Looking back, planning ahead', 'Favourite practice', 'Sitting with others in mind']],
]

const addOnWeeks: [theme: string, titles: string[]][] = [
  ['Understanding the worry', ['How this worry affects us', 'Setting up worry time']],
  ['What you can and can’t act on', ['Can I act on this?', 'Breathing through worry']],
  ['Small steps, kindly', ['One step at a time: solving a practical worry', 'Being kind to yourself under pressure']],
  ['Keeping it going', ['Small practical steps', 'Looking back, keeping it going']],
]

type Outline = Pick<ProgrammeProgress, 'programmeId' | 'title' | 'sessionsPerWeek'> & { prefix: string; cores: number }

/** Everything before the current week is done. In the current week, `done` sessions are. */
const programme = (outline: Outline, weeks: typeof calmWeeks, currentWeek: number, done: number, opensOn: string): ProgrammeProgress => ({
  programmeId: outline.programmeId,
  title: outline.title,
  status: 'active',
  pace: 'standard',
  sessionsPerWeek: outline.sessionsPerWeek,
  currentWeek,
  weeks: weeks.map(([theme, titles], index) => {
    const number = index + 1
    const state = number < currentWeek ? 'done' : number === currentWeek ? 'open' : 'locked'
    return {
      number,
      theme,
      state,
      // The date is only known once the core sessions of the week before are done.
      opensOn: number === currentWeek + 1 && done >= outline.cores ? opensOn : null,
      sessions: titles.map((title, position) => ({
        id: `${outline.prefix}W${number}-S${position + 1}`,
        title,
        core: position < outline.cores,
        minutes: 10 + 5 * (position % 3),
        state: state === 'open' ? (position < done ? 'done' : position === done ? 'open' : 'locked') : state,
      })),
    }
  }),
})

export const calmProgramme = (opensOn: string, currentWeek = 2, done = currentWeek === 1 ? 0 : 1): ProgrammeProgress =>
  programme({ programmeId: 'calm', title: 'Calm Programme', sessionsPerWeek: 5, prefix: '', cores: 3 }, calmWeeks, currentWeek, done, opensOn)

export const addOnProgramme = ({ area, title }: AddOnArea, opensOn: string, currentWeek = 1, done = 0): ProgrammeProgress =>
  programme({ programmeId: `add_on_${area}`, title, sessionsPerWeek: 2, prefix: `AO-${area}-`, cores: 2 }, addOnWeeks, currentWeek, done, opensOn)

const part = (id: string): ProgrammePart => ({ type: 'activity', ...sessionOf(activityById(id)) })

/** One example of every kind of session. */
export function programmeContent({ programmeId }: ProgrammeProgress, { id, core }: ProgrammeSession, pick: string | null): Pick<ProgrammeSessionDetail, 'parts' | 'choices'> {
  if (programmeId !== 'calm') {
    const area = programmeId.replace('add_on_', '') as LifeArea
    if (id.endsWith('W1-S1')) return { parts: [{ type: 'area_rating', area }, part('CAL-12')], choices: [] }
    if (id.endsWith('W4-S2')) return { parts: [{ type: 'area_rating', area }, part('CAL-09')], choices: [] }
    return { parts: [part('CAL-05')], choices: [] }
  }
  if (id === 'W4-S1') return { parts: [part('CAL-12'), { type: 'questions' }], choices: [] }
  if (id === 'W8-S3') return { parts: [part('CAL-09'), { type: 'questions' }], choices: [] }
  if (!core) return pick ? { parts: [part(pick)], choices: [] } : { parts: [], choices: activities.slice(4, 7) }
  return { parts: [part('CAL-12'), part('CAL-01')], choices: [] }
}
