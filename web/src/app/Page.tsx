import { type ReactNode, useEffect, useRef } from 'react'
import { hasStartedAgain } from './serviceWorker.ts'

let firstScreen = !hasStartedAgain()

type Props = {
  /** The heading and the name of the browser tab. */
  title: string
  /** For screens where the heading would repeat what is already there. It stays for screen readers. */
  titleHidden?: boolean
  children: ReactNode
}

/** Every screen starts with this. After a change of screen, focus moves to the heading. */
export function Page({ title, titleHidden = false, children }: Props) {
  const heading = useRef<HTMLHeadingElement>(null)
  useEffect(() => {
    if (firstScreen) firstScreen = false
    else heading.current?.focus({ preventScroll: true })
  }, [])
  useEffect(() => {
    const before = document.title
    document.title = title === 'Alice' ? title : `${title} | Alice`
    return () => {
      document.title = before
    }
  }, [title])
  return (
    <div className="stack stack-l">
      <h1 ref={heading} tabIndex={-1} className={titleHidden ? 'visually-hidden' : undefined}>
        {title}
      </h1>
      {children}
    </div>
  )
}
