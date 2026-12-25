import { queryOptions, useQuery, useQueryClient } from '@tanstack/react-query'
import { useEffect, useRef } from 'react'
import { useLocation } from 'react-router'
import { alice } from '../../api/alice.ts'
import type { HelpAction, HelpResource, Session } from '../../api/types.ts'
import { type OverlayState, useScreenBelow } from '../../app/controls.tsx'
import { Page } from '../../app/Page.tsx'
import { helpHref } from '../../domain/content.ts'
import { helpContent } from '../../domain/help.ts'
import { logHelpOpened } from '../../domain/helpLog.ts'
import { entryScreenOf } from '../../domain/standing.ts'
import { queries } from '../../queries/queries.ts'
import { LinkIcon, MessageIcon, PhoneIcon } from '../../ui/index.ts'
import './help.css'

const safetyResources = queryOptions({ queryKey: ['safety-resources'], queryFn: alice.safetyResources, staleTime: 10 * 60_000 })

const icons: Record<HelpAction['type'], typeof PhoneIcon> = { call: PhoneIcon, text: MessageIcon, web: LinkIcon }

function Resource({ resource: { id, name, description, hours, action } }: { resource: HelpResource }) {
  const Icon = icons[action.type]
  return (
    <li className={`help-resource${id === 'emergency' ? ' help-resource-first' : ''}`}>
      <div className="stack stack-s">
        <h2 className="help-name">{name}</h2>
        <p>{description}</p>
        <p className="small soft">{hours}</p>
      </div>
      <a
        className="button button-primary help-action"
        href={helpHref(action)}
        {...(action.type === 'web' ? { target: '_blank', rel: 'noreferrer' } : {})}
      >
        <Icon size={20} />
        {action.label}
      </a>
    </li>
  )
}

/** The people to talk to, for every screen that shows them. */
export function HelpList() {
  const { resources } = useQuery(safetyResources).data ?? helpContent
  return (
    <ul className="help-list">
      {resources.map((resource) => (
        <Resource key={resource.id} resource={resource} />
      ))}
    </ul>
  )
}

/** Logs S4 once each time the user opens help. Never when a safety check opened it: that is logged already. */
function useHelpLog() {
  const client = useQueryClient()
  const screen = entryScreenOf(useScreenBelow())
  const notice = (useLocation().state as OverlayState | null)?.notice === true
  const logged = useRef(false)
  useEffect(() => {
    if (logged.current || notice) return
    logged.current = true
    logHelpOpened(screen, client.getQueryData<Session>(queries.session().queryKey)?.signedIn)
  }, [client, notice, screen])
}

/**
 * The texts come with the app, so nothing here waits for the network. If the backend has newer ones, they replace them.
 * The words are fixed and approved as a whole: change them in config/safety.yaml, not here.
 */
export function HelpPage() {
  useHelpLog()
  const { message } = useQuery(safetyResources).data ?? helpContent
  return (
    <Page title="Talk to someone">
      <p className="lead">{message}</p>
      <HelpList />
    </Page>
  )
}
