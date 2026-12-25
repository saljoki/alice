import type { ReactNode } from 'react'
import { DoneIcon, InfoIcon, ProblemIcon } from './icons.tsx'

type Tone = 'info' | 'success' | 'error' | 'draft'

/**
 * A short message in the page. Screen readers announce it when it appears.
 * `draft` marks wording that still waits for approval, such as questionnaires with `draftWording`.
 */
export function Status({ tone = 'info', children }: { tone?: Tone; children: ReactNode }) {
  const Icon = tone === 'success' ? DoneIcon : tone === 'error' ? ProblemIcon : InfoIcon
  return (
    <div className={`status status-${tone}`} role={tone === 'error' ? 'alert' : 'status'}>
      <Icon size={22} />
      <div className="stack stack-s">{children}</div>
    </div>
  )
}
