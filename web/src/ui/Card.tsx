import type { ReactNode } from 'react'

/** For something that stands on its own on a page. Don't put a card in a card, and don't cut a text into cards. */
export function Card({ tone = 'plain', labelledBy, children }: { tone?: 'plain' | 'help'; labelledBy?: string; children: ReactNode }) {
  return (
    <section className={`card stack${tone === 'help' ? ' card-help' : ''}`} aria-labelledby={labelledBy}>
      {children}
    </section>
  )
}
