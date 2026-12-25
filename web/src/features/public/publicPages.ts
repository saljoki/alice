/** Open to everyone, signed in or not. App stores and the consent texts link to them, so the paths must stay. */
export const publicPages = [
  { path: '/support', name: 'Support' },
  { path: '/privacy', name: 'Privacy notice' },
  { path: '/terms', name: 'Terms of use' },
  { path: '/exercise', name: 'Exercise and your health' },
  { path: '/account-deletion', name: 'Deleting your account' },
] as const
