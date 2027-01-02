import { defineConfig, devices } from '@playwright/test'

import { ADMIN, API, LOG_FILE, WEB } from './e2e/places.ts'

const SIMULATOR = 'http://localhost:18090'
const DATABASE = process.env.E2E_DB ?? 'localhost:3306'

/** A database of its own, which is created when it is missing. */
const database = (name: string) => ({
  SPRING_DATASOURCE_URL: `jdbc:mysql://${DATABASE}/${name}?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&connectionTimeZone=LOCAL`,
  SPRING_DATASOURCE_USERNAME: process.env.E2E_DB_USER ?? 'root',
  SPRING_DATASOURCE_PASSWORD: process.env.E2E_DB_PASSWORD ?? '',
})

const java = (jar: string, settings: string[]) =>
  `java -Xmx350m -jar ../${jar}/target/${jar}-0.0.1-SNAPSHOT.jar ${settings.map((setting) => `--${setting}`).join(' ')}`

// The same everywhere: built-in places, no photos, and plenty of visits from one address.
const BACKEND = [
  'server.port=18080',
  `simulator.base-url=${SIMULATOR}`,
  `trippilot.allowed-origins=${WEB}`,
  `trippilot.web-url=${WEB}`,
  'trippilot.log-account-emails=true',
  `trippilot.admin-emails=${ADMIN}`,
  'trippilot.open-maps.enabled=false',
  'trippilot.photos.enabled=false',
  'geoapify.api.key=',
  'trippilot.rate-limits.auth=10000',
  'trippilot.rate-limits.planning=10000',
  'trippilot.rate-limits.guest-plans-per-hour=10000',
  `logging.file.name=${LOG_FILE}`,
]

// A browser that is installed already: Chrome on GitHub, Edge on Windows. Others: E2E_BROWSER=chromium
const browser = process.env.E2E_BROWSER ?? (process.platform === 'win32' ? 'msedge' : 'chrome')
const channel = browser === 'chromium' ? undefined : browser

/** @param settings more settings of the backend */
export const configWith = (settings: string[]) => defineConfig({
  testDir: 'e2e',
  testIgnore: 'ai/**',
  outputDir: 'node_modules/.e2e/results',
  timeout: 60_000,
  expect: { timeout: 10_000 },
  workers: 1,
  forbidOnly: Boolean(process.env.CI),
  reporter: process.env.CI
    ? [['github'], ['list'], ['html', { outputFolder: 'node_modules/.e2e/report', open: 'never' }]]
    : 'list',
  use: {
    baseURL: WEB,
    channel,
    locale: 'en-IN',
    timezoneId: 'Asia/Kolkata',
    contextOptions: { reducedMotion: 'reduce' },
    trace: 'retain-on-failure',
  },
  projects: [
    { name: 'computer', use: { ...devices['Desktop Chrome'], channel } },
    { name: 'phone', use: { ...devices['Pixel 7'], channel } },
  ],
  webServer: [
    {
      command: java('provider-simulator', ['server.port=18090', `simulator.webhook.url=${API}/api/v1/webhooks/providers`]),
      url: `${SIMULATOR}/actuator/health`,
      env: { ...database('trippilot_e2e_simulator') },
      timeout: 120_000,
    },
    {
      command: java('backend', [...BACKEND, ...settings]),
      url: `${API}/actuator/health`,
      env: { ...database('trippilot_e2e'), JWT_SECRET: 'only-for-tests-on-this-computer-0123456789' },
      timeout: 180_000,
    },
    {
      command:
        'npx vite build --outDir node_modules/.e2e/web --logLevel warn && npx vite preview --outDir node_modules/.e2e/web --port 14173 --strictPort',
      url: WEB,
      env: { VITE_API_BASE_URL: API, VITE_EMAIL_NOTE: '' },
      timeout: 120_000,
    },
  ],
})

// Without the AI, which costs money and never answers twice the same
export default configWith(['spring.ai.openai.api-key=not-configured'])
