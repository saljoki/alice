import { createHash } from 'node:crypto'
import { defineConfig, devices, type Project } from '@playwright/test'

// Each checkout gets its own port, so that two of them on one machine never test each other's build.
const port = 4200 + (createHash('sha256').update(import.meta.dirname).digest().readUInt16BE() % 700)
// Copying after a press works in Chrome itself, but in Playwright's only with this permission.
const chrome = { ...devices['Desktop Chrome'], permissions: ['clipboard-write'] }
// Firefox offers earlier entries while someone types. A click within the next few hundredths of a second, which only a
// test can do, closes that list and never reaches the page.
export const firefox = { ...devices['Desktop Firefox'], launchOptions: { firefoxUserPrefs: { 'browser.formfill.enable': false } } }
const desktop = { width: 1280, height: 860 }

/** One browser at a time: `E2E_BROWSER=webkit npm run e2e`. */
export const browser = (process.env.E2E_BROWSER ?? 'chromium') as 'chromium' | 'firefox' | 'webkit'

/** The two Chromium projects cover both layouts and both themes. */
const projects: Record<typeof browser, Project[]> = {
  chromium: [
    { name: 'phone, light', use: { ...chrome, viewport: { width: 390, height: 844 }, hasTouch: true, colorScheme: 'light' } },
    { name: 'desktop, dark', use: { ...chrome, viewport: desktop, colorScheme: 'dark' } },
  ],
  firefox: [{ name: 'Firefox, desktop', use: { ...firefox, viewport: desktop, colorScheme: 'light' } }],
  webkit: [{ name: 'WebKit, iPhone', use: { ...devices['iPhone 17'], colorScheme: 'dark' } }],
}
// Playwright would run Chromium without a word.
if (!(browser in projects)) throw new Error(`There is no E2E_BROWSER "${browser}"`)

/** Runs against the built app with the mock API. */
export default defineConfig({
  testDir: 'e2e',
  fullyParallel: true,
  forbidOnly: !!process.env.CI,
  reporter: [['list']],
  use: { baseURL: `http://localhost:${port}`, locale: 'en-GB', timezoneId: 'Europe/London', serviceWorkers: 'block' },
  projects: projects[browser],
  webServer: {
    command: `npm run preview:mock -- --port ${port} --strictPort`,
    port,
    reuseExistingServer: false,
  },
})
