import { ChoiceList } from '../../ui/index.ts'

/** The backend checks against the same limits, from config/account.yaml. */
const days = [1, 2, 3, 4, 5, 6, 7].map((value) => ({ value, label: value }))
const minutes = [15, 30, 45, 60, 75, 90, 105, 120].map((value) => ({ value, label: value }))

type QuestionProps = { value: number | null; onChange: (value: number) => void; hint?: string; error?: string | null }

export const DaysChoice = (props: QuestionProps) => (
  <ChoiceList legend="How many days a week suit you?" layout="row" options={days} {...props} />
)

export const MinutesChoice = (props: QuestionProps) => (
  <ChoiceList legend="How many minutes on one of those days?" layout="row" options={minutes} {...props} />
)
