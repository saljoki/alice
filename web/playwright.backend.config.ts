import { defineConfig, devices } from '@playwright/test'

const browsers = { chromium: devices['Desktop Chrome'], firefox: devices['Desktop Firefox'], webkit: devices['iPhone 17'] }
const browser = (process.env.E2E_BROWSER ?? 'chromium') as keyof typeof browsers

/**
 * Runs whole journeys against the real backend, which has to be running:
 * `cd backend && ./mvnw spring-boot:test-run`, after `npm run build`.
 * One at a time, because they move the backend's clock. `E2E_BROWSER=webkit` runs them in Safari's engine, as on a phone.
 */
export default defineConfig({
  testDir: 'e2e-backend',
  workers: 1,
  timeout: 120_000,
  forbidOnly: !!process.env.CI,
  reporter: [['list']],
  use: {
    ...browsers[browser],
    baseURL: process.env.ALICE_URL ?? 'http://localhost:8080',
    // WebKit takes the session cookie only over HTTPS, here with a certificate that nobody has signed (see README.md).
    ignoreHTTPSErrors: true,
    locale: 'en-GB',
    timezoneId: 'Europe/London',
    serviceWorkers: 'block',
    actionTimeout: 5000,
  },
})
