import { useQuery } from '@tanstack/react-query'
import { useState } from 'react'
import { Link } from 'react-router'
import { Page } from '../../app/Page.tsx'
import type { CurrentPlan } from '../../api/types.ts'
import { pillarNames } from '../../domain/pillars.ts'
import { applyTheme, currentTheme, type Theme } from '../../domain/theme.ts'
import { queries } from '../../queries/queries.ts'
import { BackIcon, ChoiceList } from '../../ui/index.ts'
import { publicPages } from '../public/publicPages.ts'
import { SignOut } from './SignOut.tsx'
import './settings.css'

const themes: { value: Theme; label: string }[] = [
  { value: 'system', label: 'Same as my device' },
  { value: 'light', label: 'Light' },
  { value: 'dark', label: 'Dark' },
]

const planText = (plan: CurrentPlan | null | undefined): string => {
  if (!plan || plan.plan === 'core_only') return 'No plan for now'
  if (plan.plan === 'calm') return 'The Calm Programme'
  return `A flexible week: ${plan.focusAreas.map((area) => pillarNames[area]).join(' and ')}`
}

const Row = ({ to, name, children }: { to: string; name: string; children?: string | undefined }) => (
  <li className="settings-row">
    <div>
      <Link to={to}>{name}</Link>
      {children ? <p className="small soft address">{children}</p> : null}
    </div>
    <span className="settings-next">
      <BackIcon size={20} />
    </span>
  </li>
)

export function SettingsPage() {
  const [theme, setTheme] = useState(currentTheme)
  const plan = useQuery(queries.allocation()).data?.current
  const programmes = useQuery(queries.programmes()).data
  const email = useQuery(queries.identity()).data?.email
  const running = [programmes?.calm, programmes?.addOn].flatMap((one) => (one ? [one.title] : []))
  return (
    <Page title="Settings">
      <div className="settings">
        <ul className="settings-list">
          <Row to="/settings/plan" name="Your plan">
            {planText(plan)}
          </Row>
          {running.length > 0 || programmes?.addOnOffer ? (
            <Row to="/programme" name={running.length > 1 ? 'Your programmes' : 'Your programme'}>
              {running.length > 0 ? running.join(' and ') : 'There’s something new you could try'}
            </Row>
          ) : null}
          <Row to="/settings/account" name="Your account">
            {email ?? 'Email address, signing out, deleting your account'}
          </Row>
          <Row to="/settings/privacy" name="Privacy and consent">
            What you agreed to, and a copy of your data
          </Row>
        </ul>
        <ChoiceList
          legend={<span className="settings-title">Colours</span>}
          options={themes}
          value={theme}
          onChange={(chosen) => {
            setTheme(chosen)
            applyTheme(chosen)
          }}
        />
        <section className="stack" aria-labelledby="about">
          <h2 id="about">About Alice</h2>
          <ul className="settings-list">
            {publicPages.map(({ path, name }) => (
              <Row key={path} to={path} name={name} />
            ))}
          </ul>
        </section>
        <SignOut />
      </div>
    </Page>
  )
}
