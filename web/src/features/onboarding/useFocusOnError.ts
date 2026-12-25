import { useEffect, useRef } from 'react'

/** After a press on the button, focus goes to the first field with a problem, whose message is then read out. */
export function useFocusOnError<E extends HTMLElement>(attempt: number) {
  const container = useRef<E>(null)
  useEffect(() => {
    if (attempt === 0) return
    const field = container.current?.querySelector<HTMLElement>('[aria-invalid="true"], fieldset[aria-describedby$="-error"] input')
    field?.focus()
  }, [attempt])
  return container
}
