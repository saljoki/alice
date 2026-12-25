import { Link } from 'react-router'
import { Part, PublicPage, ToAdd } from './PublicPage.tsx'

/** Follows config/retention.yaml, the Data Management sheet and D-62 to D-66. Legal owns the final text (L-6). */
export const kept: { what: string; why: string; long: string }[] = [
  { what: 'Your email address', why: 'To sign you in and to write to you about your account.', long: 'As long as you have an account. An address that you type in but don’t use in the end is gone within 3 days.' },
  { what: 'What you agreed to and when, and a note once your account is deleted', why: 'To be able to show both.', long: 'Up to 6 years after your account is gone.' },
  {
    what: 'When you signed in, and when you last used Alice',
    why: 'To keep you signed in, and to write to you before we delete an account that nobody has used for 2 years.',
    long: 'Each sign-in for 90 days. Your last visit, and when we wrote to you about it, as long as you have an account.',
  },
  {
    what: 'Your year of birth, your sex if you tell us, and the time you have',
    why: 'To check that you are an adult and to plan around your week. Your sex doesn’t change your plan. It helps us check that Alice works well for everyone.',
    long: 'As long as you have an account. If you change an answer, we keep the earlier one for 12 months.',
  },
  { what: 'Your time zone', why: 'So that your days and weeks start at the right time.', long: 'As long as you have an account.' },
  {
    what: 'Your answers to our questions',
    why: 'To suggest a plan and to point you to help.',
    long: '12 months, or a few days if you don’t finish a questionnaire. The results worked out from them stay as long as you have an account.',
  },
  {
    what: 'Your daily check-ins',
    why: 'To show you how your days have been, to choose your next activities, and to point you to help.',
    long: '12 months day by day, then as an average for each week.',
  },
  {
    what: 'Your plans and the activities you did, for how long, and how you rated them',
    why: 'To choose your next activities and to show you your history.',
    long: 'As long as you have an account. With each suggestion, we keep the results it was based on.',
  },
  { what: 'When you used an SOS exercise, and your stress before and after if you tell us', why: 'To find out whether the exercises help.', long: 'As long as you have an account.' },
  {
    what: 'When and why Alice showed you where to find help',
    why: 'To make sure that this works. The reason can be a Yes to the question about harming yourself, high scores, very high stress, or that you opened the list yourself.',
    long: 'As long as you have an account, together with the scores or ratings behind it.',
  },
  { what: 'Which parts of Alice you use', why: 'To see what works and what doesn’t.', long: '12 months. After that, we only keep numbers about everyone together.' },
  { what: 'How often a sign-in code was asked for or tried', why: 'To stop abuse. This is stored in a form that doesn’t show us your email address or internet address.', long: 'A few days.' },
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
        <p>What we delete stays in our backups for up to 35 days more.</p>
      </Part>
      <Part title="What stays with you">
        <p>What you write in a journalling activity never leaves your device. We can’t read it, and we don’t store it.</p>
      </Part>
      <Part title="Why we are allowed to use it">
        <p>
          We need your email address, your sign-ins, your year of birth, your time zone, the time you have and your activities to provide Alice to you: that is our contract with you. Answers
          about stress, anxiety and wellbeing count as health information. So does what they lead to or say about you, such as your plan, your use of SOS, which parts of Alice you use and
          when Alice showed you help. We use all of this only because you clearly agreed to it, and you can withdraw that at any time.
        </p>
        <p>The law asks us to be able to show what you agreed to, and that we deleted your account.</p>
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
        <p>Alice uses two cookies, one to keep you signed in and one to protect you from forged requests. There are no advertising or tracking cookies. Your browser also keeps:</p>
        <ul className="plain-list">
          <li>The app itself, so that help and SOS open without a connection, and your choice of colours.</li>
          <li>What you have entered while you are joining or signing in, such as your year of birth and your email address, until you are in or close the tab.</li>
          <li>
            Activities you finished, when you opened help, and when you used SOS with your stress before and after. They stay there with the number of your account until they have reached us.
            If you sign out before that, they are deleted.
          </li>
        </ul>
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
