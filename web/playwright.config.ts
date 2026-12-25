import { createHash } from 'node:crypto'
import { defineConfig, devices } from '@playwright/test'

// Each checkout gets its own port, so that two of them on one machine never test each other's build.
const port = 4200 + (createHash('sha256').update(import.meta.dirname).digest().readUInt16BE() % 700)
const chrome = devices['Desktop Chrome']

/** Runs against the built app with the mock API. Between them, the two projects cover both layouts and both themes. */
export default defineConfig({
  testDir: 'e2e',
  fullyParallel: true,
  forbidOnly: !!process.env.CI,
  reporter: [['list']],
  use: { baseURL: `http://localhost:${port}`, locale: 'en-GB', timezoneId: 'Europe/London', serviceWorkers: 'block' },
  projects: [
    { name: 'phone, light', use: { ...chrome, viewport: { width: 390, height: 844 }, hasTouch: true, colorScheme: 'light' } },
    { name: 'desktop, dark', use: { ...chrome, viewport: { width: 1280, height: 860 }, colorScheme: 'dark' } },
  ],
  webServer: {
    command: `npm run preview:mock -- --port ${port} --strictPort`,
    port,
    reuseExistingServer: false,
  },
})
