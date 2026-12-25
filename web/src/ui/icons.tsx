import type { ReactNode } from 'react'
import type { Pillar } from '../api/types.ts'

type IconProps = { size?: number; label?: string }

const Icon = ({ size = 24, label, children }: IconProps & { children: ReactNode }) => (
  <svg
    width={size}
    height={size}
    viewBox="0 0 24 24"
    fill="none"
    stroke="currentColor"
    strokeWidth="2"
    strokeLinecap="round"
    strokeLinejoin="round"
    {...(label ? { role: 'img', 'aria-label': label } : { 'aria-hidden': true })}
  >
    {children}
  </svg>
)

export const HomeIcon = (props: IconProps) => (
  <Icon {...props}>
    <path d="M4 11.5 12 5l8 6.5V19a1 1 0 0 1-1 1h-4.5v-5h-5v5H5a1 1 0 0 1-1-1z" />
  </Icon>
)
export const PlanIcon = (props: IconProps) => (
  <Icon {...props}>
    <path d="M3 19c4 0 5-9 9-9s5 9 9 9M3 19h18" />
    <circle cx="18" cy="6" r="2" />
  </Icon>
)
export const HistoryIcon = (props: IconProps) => (
  <Icon {...props}>
    <path d="M5 6h14M5 12h14M5 18h8" />
  </Icon>
)
export const SettingsIcon = (props: IconProps) => (
  <Icon {...props}>
    <path d="M4 8h9M19 8h1M4 16h1M11 16h9" />
    <circle cx="16" cy="8" r="2.5" />
    <circle cx="8" cy="16" r="2.5" />
  </Icon>
)
export const HelpIcon = (props: IconProps) => (
  <Icon {...props}>
    <path d="M12 20.5 4.6 13a4.6 4.6 0 0 1 6.5-6.5l.9.9.9-.9a4.6 4.6 0 0 1 6.5 6.5z" />
  </Icon>
)
export const PhoneIcon = (props: IconProps) => (
  <Icon {...props}>
    <path d="M6 4h3l1.5 4.5L8.4 10a12 12 0 0 0 5.6 5.6l1.5-2.1L20 15v3a2 2 0 0 1-2.2 2A15.5 15.5 0 0 1 4 6.2 2 2 0 0 1 6 4z" />
  </Icon>
)
export const MessageIcon = (props: IconProps) => (
  <Icon {...props}>
    <path d="M5 5h14a1 1 0 0 1 1 1v9a1 1 0 0 1-1 1h-7l-4.5 3.5V16H5a1 1 0 0 1-1-1V6a1 1 0 0 1 1-1z" />
  </Icon>
)
export const LinkIcon = (props: IconProps) => (
  <Icon {...props}>
    <path d="M10 6H6a1 1 0 0 0-1 1v11a1 1 0 0 0 1 1h11a1 1 0 0 0 1-1v-4M14 5h5v5M19 5l-8 8" />
  </Icon>
)
export const CloseIcon = (props: IconProps) => (
  <Icon {...props}>
    <path d="m6 6 12 12M18 6 6 18" />
  </Icon>
)
export const BackIcon = (props: IconProps) => (
  <Icon {...props}>
    <path d="m14.5 5.5-6.5 6.5 6.5 6.5" />
  </Icon>
)
export const DoneIcon = (props: IconProps) => (
  <Icon {...props}>
    <path d="m5 12.5 4.5 4.5L19 7.5" />
  </Icon>
)
export const InfoIcon = (props: IconProps) => (
  <Icon {...props}>
    <circle cx="12" cy="12" r="8.5" />
    <path d="M12 11v5M12 7.8v.1" />
  </Icon>
)
export const ProblemIcon = (props: IconProps) => (
  <Icon {...props}>
    <path d="M12 4 2.8 19.5h18.4zM12 10v4M12 16.8v.1" />
  </Icon>
)

/** Each pillar is a piece of the landscape: a hill to walk up, two hills that meet, still water. */
const pillarShapes: Record<Pillar, ReactNode> = {
  move: (
    <>
      <path fill="var(--move)" d="M3 34C12 33 16 11 25 11s13 14 20 23v11H3z" />
      <path stroke="var(--on-pillar)" strokeWidth="3" strokeLinecap="round" d="M15 45c-1-8 13-6 11-14-1-5-5-5-3-10" />
    </>
  ),
  connect: (
    <>
      <path fill="var(--connect)" d="M3 45V31c2-9 7-13 13-13s12 6 13 16v11z" />
      <path
        fill="var(--connect)"
        stroke="var(--on-pillar)"
        strokeWidth="3"
        strokeLinejoin="round"
        d="M20 43.5c0-12 5-18.5 12-18.5s11.500 7 11.500 18.500z"
      />
    </>
  ),
  calm: (
    <>
      <path fill="var(--calm)" d="M3 24c7-4 14 4 21 0s14-4 21 0v21H3z" />
      <path stroke="var(--on-pillar)" strokeWidth="3" strokeLinecap="round" d="M12 31h16M22 38h15" />
      <circle cx="33" cy="12" r="5" fill="var(--calm)" />
    </>
  ),
}

export const PillarIcon = ({ pillar, size = 32, label }: IconProps & { pillar: Pillar }) => (
  <svg
    width={size}
    height={size}
    viewBox="0 0 48 48"
    fill="none"
    {...(label ? { role: 'img', 'aria-label': label } : { 'aria-hidden': true })}
  >
    {pillarShapes[pillar]}
  </svg>
)
