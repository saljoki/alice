import { LinkButton } from '../ui/Button.tsx'
import { Page } from './Page.tsx'

export const NotFoundPage = () => (
  <Page title="This page doesn’t exist">
    <p>The address may be mistyped, or the page has moved.</p>
    <div>
      <LinkButton to="/">Go to Home</LinkButton>
    </div>
  </Page>
)
