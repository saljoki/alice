/* Written into dist/sw.js by the build, which fills in the two values below. */
const VERSION = '__VERSION__'
const FILES = __FILES__

const CACHE = `alice-${VERSION}`

self.addEventListener('install', (event) => {
  event.waitUntil(
    caches
      .open(CACHE)
      // Names under /assets/ change with their content, so what the page has just loaded isn't loaded twice.
      .then((cache) => cache.addAll(FILES.map((url) => new Request(url, { cache: url.startsWith('/assets/') ? 'default' : 'reload' }))))
      .then(() => self.skipWaiting()),
  )
})

self.addEventListener('activate', (event) => {
  event.waitUntil(
    caches
      .keys()
      .then((names) => Promise.all(names.filter((name) => name !== CACHE).map((name) => caches.delete(name))))
      .then(() => self.clients.claim()),
  )
})

/** Servers answer with Vary headers that differ between how a file was stored and how a page asks for it. */
const stored = (request) => caches.match(request, { ignoreVary: true })

/** The newest page when the network answers soon, otherwise the stored one. */
async function page(request) {
  const kept = await stored('/index.html')
  const timeout = AbortSignal.timeout(kept ? 3000 : 30000)
  try {
    const answer = await fetch(request, { signal: timeout })
    return answer.ok || answer.type === 'opaqueredirect' || !kept ? answer : kept
  } catch {
    return kept ?? Response.error()
  }
}

self.addEventListener('fetch', (event) => {
  const { request } = event
  const url = new URL(request.url)
  if (request.method !== 'GET' || url.origin !== self.location.origin) return
  if (url.pathname.startsWith('/api/') || url.pathname.startsWith('/actuator/')) return
  if (request.mode === 'navigate') event.respondWith(page(request))
  else event.respondWith(stored(request).then((kept) => kept ?? fetch(request)))
})
