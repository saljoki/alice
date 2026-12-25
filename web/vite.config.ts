import { createHash } from 'node:crypto'
import { readFileSync } from 'node:fs'
import react from '@vitejs/plugin-react'
import type { Plugin } from 'vite'
import { defineConfig } from 'vitest/config'
import { mockApi } from './mock/plugin.ts'

/** Writes sw.js with the list of everything the app needs to start with no network. */
function serviceWorker(): Plugin {
  return {
    name: 'alice-service-worker',
    apply: 'build',
    generateBundle(_, bundle) {
      const files = ['/index.html', '/icon.svg', ...Object.keys(bundle).filter((name) => /\.(js|css|woff2)$/.test(name)).map((name) => `/${name}`)]
      const worker = readFileSync(new URL('src/app/sw.js', import.meta.url), 'utf8')
      const content = [worker, ...files.toSorted(), readFileSync(new URL('index.html', import.meta.url), 'utf8')]
      const version = createHash('sha256').update(content.join('\n')).digest('hex').slice(0, 12)
      this.emitFile({
        type: 'asset',
        fileName: 'sw.js',
        source: worker.replace('__VERSION__', version).replace('__FILES__', JSON.stringify(files)),
      })
    },
  }
}

const mocked = process.env.ALICE_MOCK === '1'

export default defineConfig({
  plugins: [react(), serviceWorker(), mocked && mockApi()],
  build: {
    // light-dark() and @layer work here natively. Older browsers are a few per cent and would need twice the CSS.
    target: ['chrome123', 'edge123', 'firefox121', 'safari17.5'],
    assetsInlineLimit: 0,
  },
  server: { port: 5173, proxy: mocked ? undefined : { '/api': 'http://localhost:8080' } },
  preview: { port: 4173 },
  test: { include: ['src/**/*.test.ts?(x)', 'mock/**/*.test.ts'], environment: 'jsdom' },
})
