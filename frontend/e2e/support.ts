import { readFileSync } from 'node:fs'

import { expect, test as base, type Page } from '@playwright/test'

import { POLICIES_VERSION } from '../src/lib/policies.ts'
import { ADMIN, API, LOG_FILE } from './places.ts'

export const PASSWORD = 'Only-For-Tests-1'

/** Every page is watched: a test fails if the website itself has an error, even if nobody sees it. */
export const test = base.extend<{ watched: void }>({
  watched: [
    async ({ page }, go) => {
      const errors: string[] = []
      page.on('pageerror', (error) => errors.push(error.message))
      // Nothing from outside: maps would make the tests slow, and fail when those servers do.
      await page.route(/^https?:\/\/(?!localhost)/, (route) => route.abort())
      await go()
      expect(errors, 'errors of the website').toEqual([])
    },
    { auto: true },
  ],
})

export { expect }

/** "2027-03-04", some days from today */
export function inDays(days: number): string {
  const date = new Date()
  date.setDate(date.getDate() + days)
  return date.toLocaleDateString('en-CA')
}

export const newEmail = () => `e2e-${crypto.randomUUID()}@example.com`

/** What the newest email to somebody says. Without a mail server, the backend writes it into its log. */
export async function emailed(email: string, what: 'code' | 'link'): Promise<string> {
  const pattern = new RegExp(`Email to ${email}: \\w+ \\{.*?${what}=([^,}\\s]+)`, 'g')
  let found = ''
  await expect
    .poll(() => {
      found = [...readFileSync(LOG_FILE, 'utf8').matchAll(pattern)].at(-1)?.[1] ?? ''
      return found
    }, `the ${what} for ${email}`)
    .not.toBe('')
  return found
}

interface Login {
  accessToken: string
  userId: number
}

/** Talks to the backend directly. Gives the text if the answer is not JSON. */
export async function call<T>(page: Page, method: string, path: string, data?: unknown, token?: string): Promise<T> {
  const response = await page.request.fetch(`${API}/api/v1/${path}`, {
    method,
    data,
    headers: token ? { Authorization: `Bearer ${token}` } : {},
  })
  expect(response.ok(), `${method} ${path}: ${response.status()} ${await response.text()}`).toBe(true)
  const body = await response.text()
  const isJson = response.headers()['content-type']?.includes('json')
  return (isJson ? JSON.parse(body) : body) as T
}

/** A new account that is signed in already, for tests that are about something else. */
export async function signedIn(page: Page, firstName = 'Asha') {
  const email = newEmail()
  const login = await register(page, email, firstName)
  await startSignedIn(page, login.userId)
  return { email, token: login.accessToken }
}

/** The account of the admin stays in the database, so only the first test makes it. */
export async function signedInAsAdmin(page: Page) {
  const response = await page.request.post(`${API}/api/v1/auth/login`, {
    data: { email: ADMIN, password: PASSWORD, remember: true },
  })
  const login = response.ok() ? ((await response.json()) as Login) : await register(page, ADMIN, 'Team')
  await startSignedIn(page, login.userId)
  return { token: login.accessToken }
}

async function register(page: Page, email: string, firstName: string): Promise<Login> {
  const { registrationId } = await call<{ registrationId: string }>(page, 'POST', 'auth/register', {
    email,
    password: PASSWORD,
    firstName,
    policiesVersion: POLICIES_VERSION,
  })
  const code = await emailed(email, 'code')
  return call<Login>(page, 'POST', `auth/register/${registrationId}/confirm`, { code, remember: true })
}

async function startSignedIn(page: Page, userId: number) {
  await page.addInitScript((id) => {
    // Only the first time, so that signing out works in the test, too.
    if (sessionStorage.getItem('e2e')) return
    sessionStorage.setItem('e2e', 'started')
    localStorage.setItem('trippilot_signed_in', String(id))
  }, userId)
}

/** A saved trip from Delhi to Jaipur by train. */
export async function savedTrip(page: Page, token: string): Promise<number> {
  const { id } = await call<{ id: number }>(
    page,
    'POST',
    'planning/plans',
    {
      origin: 'Delhi',
      destination: 'Jaipur',
      startDate: inDays(40),
      endDate: inDays(43),
      travelers: 2,
      transport: 'TRAIN',
    },
    token,
  )
  const { tripId } = await call<{ tripId: number }>(page, 'POST', `planning/sessions/${id}/approve`, {}, token)
  return tripId
}
