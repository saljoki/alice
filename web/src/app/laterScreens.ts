import { type ComponentType, lazy } from 'react'

/**
 * Screens that nobody needs in the first second. They load when they are opened, or from the service worker, which
 * keeps all of them on the device. Everything else starts with the app, help and SOS above all.
 */
const later = <Name extends string>(load: () => Promise<Record<Name, ComponentType>>, name: Name) =>
  lazy(async () => ({ default: (await load())[name] }))

const assessment = () => import('../features/assessment/screens.ts')
export const QuestionnairesPage = later(assessment, 'QuestionnairesPage')
export const QuestionnairePage = later(assessment, 'QuestionnairePage')

export const SessionPage = later(() => import('../features/plan/SessionPage.tsx'), 'SessionPage')

const programme = () => import('../features/programme/screens.ts')
export const ProgrammePage = later(programme, 'ProgrammePage')
export const ProgrammeSessionPage = later(programme, 'ProgrammeSessionPage')

const settings = () => import('../features/settings/screens.ts')
export const SettingsPage = later(settings, 'SettingsPage')
export const PlanSettingsPage = later(settings, 'PlanSettingsPage')
export const AccountPage = later(settings, 'AccountPage')
export const PrivacyPage = later(settings, 'PrivacyPage')

const publicPages = () => import('../features/public/screens.ts')
export const SupportPage = later(publicPages, 'SupportPage')
export const PrivacyNoticePage = later(publicPages, 'PrivacyNoticePage')
export const TermsPage = later(publicPages, 'TermsPage')
export const ExercisePage = later(publicPages, 'ExercisePage')
export const AccountDeletionPage = later(publicPages, 'AccountDeletionPage')
