/** Keeps the app itself on the device, so that help opens with no network. It never stores an answer of the API. */
export function registerServiceWorker(): void {
  if (!import.meta.env.PROD || !('serviceWorker' in navigator)) return
  window.addEventListener('load', () => {
    // Without it, everything still works online.
    navigator.serviceWorker.register('/sw.js').catch(() => undefined)
  })
}
