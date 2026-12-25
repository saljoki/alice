/** Keeps the app itself on the device, so that help opens with no network. It never stores an answer of the API. */
export function registerServiceWorker(): void {
  if (!import.meta.env.PROD || !('serviceWorker' in navigator)) return
  window.addEventListener('load', () => {
    // Without it, everything still works online.
    navigator.serviceWorker.register('/sw.js').catch(() => undefined)
  })
}

/**
 * A new release removes the files of the one before. A page that has been open since then can't load its later screens
 * any more, so it starts again with the new files, on the screen that was asked for. At most once a minute.
 */
export function reloadAfterRelease(): void {
  window.addEventListener('vite:preloadError', () => {
    const last = 'alice.reloaded-at'
    if (!navigator.onLine || Date.now() - Number(sessionStorage.getItem(last)) < 60_000) return
    sessionStorage.setItem(last, String(Date.now()))
    window.location.reload()
  })
}
