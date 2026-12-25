import { useEffect, useRef } from 'react'

/** A new stage of the same page starts at its top, in the page or in the dialog that SOS lies in. */
export function useTopOf(stage: string): void {
  const shown = useRef(stage)
  useEffect(() => {
    if (shown.current === stage) return
    shown.current = stage
    // The new heading has the focus by now.
    const scroller = document.activeElement?.closest('dialog') ?? document.scrollingElement
    scroller?.scrollTo(0, 0)
  }, [stage])
}
