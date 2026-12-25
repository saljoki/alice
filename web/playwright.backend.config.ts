import { defineConfig, devices } from '@playwright/test'

/**
 * Runs whole journeys against the real backend, which has to be running:
 * `cd backend && ./mvnw spring-boot:test-run`, after `npm run build`.
 * One at a time, because they move the backend's clock.
 */
export default defineConfig({
  testDir: 'e2e-backend',
  workers: 1,
  timeout: 120_000,
  forbidOnly: !!process.env.CI,
  reporter: [['list']],
  use: {
    ...devices['Desktop Chrome'],
    baseURL: process.env.ALICE_URL ?? 'http://localhost:8080',
    locale: 'en-GB',
    timezoneId: 'Europe/London',
    serviceWorkers: 'block',
    actionTimeout: 5000,
  },
})
