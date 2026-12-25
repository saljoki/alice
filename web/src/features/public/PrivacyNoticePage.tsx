import { Link } from 'react-router'
import { Part, PublicPage, ToAdd } from './PublicPage.tsx'

/** Follows the Data Management sheet and D-62 to D-66. Legal owns the final text (L-6). */
const kept: { what: string; why: string; long: string }[] = [
  { what: 'Your email address', why: 'To sign you in and to write to you about your account.', long: 'As long as you have an account.' },
  { what: 'What you agreed to, and when', why: 'To be able to show that you agreed.', long: 'Up to 6 years after your account is gone.' },
  { what: 'Your year of birth, your sex if you tell us, and the time you have', why: 'To check that you are an adult and to plan around your week.', long: 'As long as you have an account. If you change an answer, we keep the earlier one for 12 months.' },
  { what: 'Your answers to our questions', why: 'To suggest a plan and to point you to help.', long: '12 months. The results worked out from them stay as long as you have an account.' },
  { what: 'Your daily check-ins', why: 'To show you how your days have been, and to point you to help.', long: '12 months day by day, then as an average for each week.' },
  { what: 'Your plans and the activities you did', why: 'To choose your next activities and to show you your history.', long: 'As long as you have an account.' },
  { what: 'When Alice showed you where to find help', why: 'To make sure that this works.', long: 'As long as you have an account.' },
  { what: 'How the app is used', why: 'To see what works and what doesn’t.', long: '12 months.' },
]

export function PrivacyNoticePage() {
  return (
    <PublicPage title="Privacy notice" intro="What Alice knows about you, what it’s for, and what you can do about it.">
      <Part title="Who looks after your data">
        <p>
          Alice is published by <ToAdd>name and address of the company</ToAdd>. That company decides how your data is used and is responsible for it. You can reach the person in charge of
          data protection at <ToAdd>contact address</ToAdd>.
        </p>
      </Part>
      <Part title="What we keep, why, and for how long">
        <dl className="keeps">
          {kept.map(({ what, why, long }) => (
            <div key={what}>
              <dt>{what}</dt>
              <dd>{why}</dd>
              <dd className="soft small">{long}</dd>
            </div>
          ))}
        </dl>
        <p>Your height and weight, if we ask for them, are used once to work out your body mass index. Only that number is kept.</p>
      </Part>
      <Part title="What stays with you">
        <p>What you write in a journalling activity never leaves your device. We can’t read it, and we don’t store it.</p>
      </Part>
      <Part title="Why we are allowed to use it">
        <p>
          We need your email address, your year of birth and your activities to provide Alice to you: that is our contract with you. Answers about stress, anxiety and wellbeing count as
          health information. We use them only because you clearly agreed to it, and you can withdraw that at any time.
        </p>
      </Part>
      <Part title="How your plan is chosen">
        <p>
          Fixed rules turn your answers into a suggestion. No person reads your answers for this, and there is no artificial intelligence involved. It is only a suggestion: you can change
          it or say no.
        </p>
      </Part>
      <Part title="Who else sees it">
        <p>
          We don’t sell your data, and nobody gets it for their own purposes. Companies that run our servers and send our emails handle it for us, under contract:{' '}
          <ToAdd>list of these companies and where they are</ToAdd>. We may have to pass data on when the law requires it.
        </p>
      </Part>
      <Part title="On your device">
        <p>
          Alice uses two cookies, one to keep you signed in and one to protect you from forged requests. Your choice of colours and things that couldn’t be sent yet are stored in your
          browser. There are no advertising or tracking cookies.
        </p>
      </Part>
      <Part title="Your rights">
        <ul className="plain-list">
          <li>
            See and keep a copy of your data, or change your consent, under <Link to="/settings/privacy">Privacy and consent</Link>.
          </li>
          <li>
            Have your account deleted: <Link to="/account-deletion">how that works</Link>.
          </li>
          <li>Ask us to correct something, to use it less, or to stop. We answer within a month.</li>
          <li>
            Complain to us through <Link to="/support">Support</Link>, or to the Information Commissioner’s Office at{' '}
            <a href="https://ico.org.uk" target="_blank" rel="noreferrer">
              ico.org.uk
            </a>
            .
          </li>
        </ul>
      </Part>
    </PublicPage>
  )
}
