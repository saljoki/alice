import { Link } from 'react-router'
import { OverlayLink } from '../../app/controls.tsx'
import { Card } from '../../ui/index.ts'
import { Part, PublicPage, ToAdd } from './PublicPage.tsx'

export function SupportPage() {
  return (
    <PublicPage title="Support" intro="Help with the app itself, and how to reach us." draft={null}>
      <Card tone="help" labelledBy="someone">
        <h2 id="someone">Not doing so well?</h2>
        <p>We can help with the app, but we aren’t a crisis service. These people are there for you now.</p>
        <div>
          <OverlayLink to="/help" className="button button-primary">
            See who you can talk to
          </OverlayLink>
        </div>
      </Card>
      <Part title="The sign-in code doesn’t arrive">
        <p>It can take a minute or two. Look in your junk folder, and check that the address is spelled correctly. If you ask for several codes, only the newest one works.</p>
      </Part>
      <Part title="I can’t get into my old email address any more">
        <p>
          You can change the address under <Link to="/settings/account">Your account</Link>, but for your safety we first send a code to the old one. If you can’t read it there, write to us:{' '}
          <ToAdd>how we make sure that it’s you</ToAdd>.
        </p>
      </Part>
      <Part title="An activity doesn’t suit me">
        <p>
          You can swap or skip any activity in your week, and change your whole plan under <Link to="/settings/plan">Your plan</Link>.
        </p>
      </Part>
      <Part title="Write to us">
        <p>
          <ToAdd>support email address and how soon we answer</ToAdd>
        </p>
        <p>Please don’t send us details about your health. We don’t need them to help you with the app.</p>
      </Part>
      <Part title="Something to complain about">
        <p>
          Tell us, and we’ll look into it: <ToAdd>complaints contact and steps</ToAdd>. If it’s about your data, you can also go to the Information Commissioner’s Office at{' '}
          <a href="https://ico.org.uk" target="_blank" rel="noreferrer">
            ico.org.uk
          </a>
          .
        </p>
      </Part>
    </PublicPage>
  )
}
