import { Button } from '../ui/Button.tsx'
import { HelpIcon } from '../ui/icons.tsx'
import { Page } from './Page.tsx'
import './frames.css'

/**
 * When a screen fails to draw. Help stays within reach even then (D-39). These are plain links on purpose: the usual
 * controls would keep the broken screen below them, which would break again.
 */
export const BrokenPage = () => (
  <div className="focus-frame">
    <header className="top-bar">
      <a href="/" className="wordmark">
        Alice
      </a>
      <div className="top-controls">
        <a href="/sos" className="sos-control">
          SOS<span className="visually-hidden"> breathing exercises</span>
        </a>
        <a href="/help" className="help-control">
          <HelpIcon size={18} />I need more help
        </a>
      </div>
    </header>
    <main className="content">
      <Page title="This page got stuck">
        <p>Loading it again usually helps. Everything you have saved is still there.</p>
        <div>
          <Button onClick={() => window.location.reload()}>Load again</Button>
        </div>
      </Page>
    </main>
  </div>
)
