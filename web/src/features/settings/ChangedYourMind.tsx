import { Link } from 'react-router'

/** During onboarding there is no menu yet, and the consent text says that people can change their mind in the settings. */
export const ChangedYourMind = () => (
  <p className="soft small">
    Changed your mind? You can withdraw your consent or delete your account under <Link to="/settings/privacy">Privacy and consent</Link>.
  </p>
)
