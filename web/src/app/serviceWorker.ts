/** Keeps the app itself on the device, so that help opens with no network. It never stores an answer of the API. */
export function registerServiceWorker(): void {
  if (!import.meta.env.PROD || !('serviceWorker' in navigator)) return
  window.addEventListener('load', () => {
    // Without it, everything still works online.
    navigator.serviceWorker.register('/sw.js').catch(() => undefined)
  })
}

const startedAgain = 'alice.started-again'

/** Whether this page is such a new start. For the user it is a change of screen, not a first visit. Says so once. */
export function hasStartedAgain(): boolean {
  const yes = sessionStorage.getItem(startedAgain) !== null
  sessionStorage.removeItem(startedAgain)
  return yes
}

/**
 * A new release removes the files of the one before. A page that has been open since then can't load its later screens
 * any more, so it starts again with the new files, on the screen that was asked for. At most once a minute, and only
 * when the server answers: otherwise the error page of the browser would replace an app that still works.
 */
export async function startAgainAfterRelease(isWanted: () => boolean): Promise<boolean> {
  const last = 'alice.reloaded-at'
  if (Date.now() - Number(sessionStorage.getItem(last)) < 60_000) return false
  const answers = await fetch('/', { cache: 'no-store', signal: AbortSignal.timeout(5000) }).then(
    ({ ok }) => ok,
    () => false,
  )
  if (!answers || !isWanted()) return false
  sessionStorage.setItem(last, String(Date.now()))
  sessionStorage.setItem(startedAgain, 'yes')
  window.location.reload()
  return true
}
