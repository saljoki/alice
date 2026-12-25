import { Link } from 'react-router'
import { Part, PublicPage, ToAdd } from './PublicPage.tsx'

export function TermsPage() {
  return (
    <PublicPage title="Terms of use" intro="The agreement between you and us, in as few words as we could manage.">
      <Part title="Who we are">
        <p>
          Alice is published by <ToAdd>name, address and company number</ToAdd>. By creating an account you agree to these terms.
        </p>
      </Part>
      <Part title="What Alice is">
        <p>
          Alice supports your everyday wellbeing with check-ins, activities and breathing exercises. It isn’t a medical service. It doesn’t diagnose or treat anything, and it doesn’t replace
          a doctor, a therapist or any other professional.
        </p>
        <p>Nobody watches your answers or check-ins live. If you or someone else is in immediate danger, call 999.</p>
      </Part>
      <Part title="Who can use it">
        <p>Alice is for people aged 18 and over in the UK. Your account is for you alone, so please don’t share your sign-in codes.</p>
      </Part>
      <Part title="What it costs">
        <p>Alice is free. If that ever changes, we tell you first, and nothing you have to pay for starts without your agreement.</p>
      </Part>
      <Part title="Doing the activities">
        <p>
          You decide what you do and how far you go. Please read <Link to="/exercise">Exercise and your health</Link> before you start moving more.
        </p>
      </Part>
      <Part title="What’s ours and what’s yours">
        <p>The texts, pictures and exercises in Alice belong to us or to people who let us use them. Use them for yourself, but don’t copy or sell them. What you write and enter stays yours.</p>
      </Part>
      <Part title="When things go wrong">
        <p>
          We work carefully, but we can’t promise that Alice is always there or free of mistakes. Your legal rights stay as they are, and nothing here limits our responsibility where the law
          doesn’t allow it. <ToAdd>liability wording from the lawyer</ToAdd>
        </p>
      </Part>
      <Part title="Leaving">
        <p>
          You can stop at any time and <Link to="/account-deletion">delete your account</Link>. If we have to close yours or end Alice, we tell you in good time, so that you can take your
          data with you.
        </p>
      </Part>
      <Part title="Changes and the law">
        <p>
          If we change these terms in a way that matters to you, we ask you again. The law that applies is <ToAdd>to be confirmed by the lawyer</ToAdd>.
        </p>
      </Part>
    </PublicPage>
  )
}
