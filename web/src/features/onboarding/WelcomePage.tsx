import { Page } from '../../app/Page.tsx'
import { Landscape, LinkButton } from '../../ui/index.ts'
import { PublicLinks } from '../public/PublicPage.tsx'
import './onboarding.css'

export function WelcomePage() {
  return (
    <div className="welcome">
      <div className="welcome-scene">
        <Landscape />
      </div>
      <Page title="A few good minutes, most days">
        <p className="lead">
          A quick daily check-in, breathing exercises for the hard moments, and a small weekly plan that suits you.
        </p>
        <div className="welcome-actions">
          <LinkButton to="/join">Get started</LinkButton>
          <LinkButton to="/sign-in" variant="secondary">
            Sign in
          </LinkButton>
        </div>
        <p className="small soft">For adults in the UK. Alice supports your wellbeing and doesn’t replace professional care.</p>
        <PublicLinks only={['/support', '/privacy', '/terms']} />
      </Page>
    </div>
  )
}
