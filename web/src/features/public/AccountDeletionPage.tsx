import { LinkButton } from '../../ui/index.ts'
import { Part, PublicPage, ToAdd } from './PublicPage.tsx'

export function AccountDeletionPage() {
  return (
    <PublicPage title="Deleting your account" intro="You can delete your Alice account yourself, at any time. You don’t have to give a reason.">
      <Part title="How to do it">
        <ol className="plain-list plain-list-numbered">
          <li>Sign in and open Settings, then Your account.</li>
          <li>Choose “Delete my account” and confirm.</li>
          <li>We may send you a code, to check that it’s really you.</li>
        </ol>
        <div>
          <LinkButton to="/settings/account">Go to your account</LinkButton>
        </div>
      </Part>
      <Part title="If you can’t sign in">
        <p>
          Write to <ToAdd>support email address</ToAdd> from the address you use for Alice, and we’ll do it for you.
        </p>
      </Part>
      <Part title="What happens then">
        <ul className="plain-list">
          <li>Your account closes at once. You can still sign in to download a copy of your data.</li>
          <li>Within 30 days we delete your email address, answers, results, check-ins, plans, activities and everything else in your account. We show you the date.</li>
          <li>Our backups are overwritten within 35 days after that.</li>
        </ul>
      </Part>
      <Part title="What we have to keep">
        <p>A record of what you agreed to and when, and a note that your account was deleted. The law asks us to be able to show both. We keep them for up to 6 years.</p>
      </Part>
      <Part title="Only want a break?">
        <p>You don’t have to delete anything. Alice doesn’t mind waiting. After two years without a visit we write to you before we delete an unused account.</p>
      </Part>
    </PublicPage>
  )
}
