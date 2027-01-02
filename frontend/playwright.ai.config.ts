import { existsSync, readFileSync } from 'node:fs'
import { parseEnv } from 'node:util'

import { configWith } from './playwright.config.ts'

// Only what the AI needs, from the file ".env" next to the services. The key is never part of a command or a report.
const settings = existsSync('../.env') ? parseEnv(readFileSync('../.env', 'utf8')) : {}
for (const name of ['OPENAI_API_KEY', 'OPENAI_MODEL', 'OPENAI_BASE_URL']) {
  if (settings[name]) process.env[name] ??= settings[name]
}
if (!process.env.OPENAI_API_KEY) throw new Error('Set OPENAI_API_KEY in the file .env first. Every run costs a little.')

/** Conversations with the real model. They cost money, so they only run when somebody asks for them. */
export default {
  ...configWith([]),
  testDir: 'e2e/ai',
  testIgnore: [],
  timeout: 240_000,
  projects: [{ name: 'ai' }],
}
