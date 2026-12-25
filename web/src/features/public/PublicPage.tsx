import type { ReactNode } from 'react'
import { Link, useLocation } from 'react-router'
import { Page } from '../../app/Page.tsx'
import { Status } from '../../ui/index.ts'
import { publicPages } from './publicPages.ts'
import '../settings/settings.css'
import './public.css'

/** Something that has to be filled in before launch. It must look unfinished, so that nobody publishes it by mistake. */
export const ToAdd = ({ children }: { children: ReactNode }) => <mark className="to-add">[{children}]</mark>

export const Part = ({ title, children }: { title: string; children: ReactNode }) => (
  <section className="stack stack-s public-part">
    <h2>{title}</h2>
    {children}
  </section>
)

type Props = { title: string; intro: string; draft?: keyof typeof drafts | null; children: ReactNode }

const drafts = {
  legal: 'A lawyer still has to check it, and the parts in brackets are missing. It isn’t in force yet.',
  exercise: 'A lawyer and someone with medical training still have to check it.',
}

/** For reading, not for doing: one column, and the way to the other pages at the end. */
export function PublicPage({ title, intro, draft = 'legal', children }: Props) {
  const { pathname } = useLocation()
  return (
    <Page title={title}>
      <div className="stack">
        {draft ? (
          <Status tone="draft">
            <p>
              <strong>This is a draft.</strong> {drafts[draft]}
            </p>
          </Status>
        ) : null}
        <p className="lead">{intro}</p>
      </div>
      {children}
      <nav className="public-nav" aria-label="More about Alice">
        <ul className="public-links">
          {publicPages
            .filter(({ path }) => path !== pathname)
            .map(({ path, name }) => (
              <li key={path}>
                <Link to={path}>{name}</Link>
              </li>
            ))}
        </ul>
      </nav>
    </Page>
  )
}

/** The small print under a first screen. */
export const PublicLinks = ({ only }: { only: readonly (typeof publicPages)[number]['path'][] }) => (
  <ul className="small public-links">
    {publicPages
      .filter(({ path }) => only.includes(path))
      .map(({ path, name }) => (
        <li key={path}>
          <Link to={path}>{name}</Link>
        </li>
      ))}
  </ul>
)
