import type { LoginResponse } from '../types/auth'
import { API_BASE_URL, reachServer, toApiError } from './http'

/**
 * Keeps this browser signed in. The access token works for a few minutes and only lives in memory. A cookie
 * that scripts cannot read gets the next one, also after the browser was closed.
 */
const AUTH = `${API_BASE_URL}/api/v1/auth`

/** Holds the user's number, not a secret. It tells visitors and people who are signed in apart. */
const SIGNED_IN = 'trippilot_signed_in'

let current: { token: string; userId: number; renewAt: number } | null = null
let renewing: Promise<string> | null = null
let ended: () => void = () => undefined

function readMark(): string | null {
  try {
    return localStorage.getItem(SIGNED_IN)
  } catch {
    return null
  }
}

function writeMark(userId: number | null) {
  try {
    if (userId === null) localStorage.removeItem(SIGNED_IN)
    else localStorage.setItem(SIGNED_IN, String(userId))
  } catch {
    // Without storage, people sign in again the next time.
  }
}

export const wasSignedIn = () => readMark() !== null

/** The listener hears when the login is over: after a long time, or because of another device or tab. */
export function onSessionEnd(listener: () => void) {
  ended = listener
}

export function keepSession(login: LoginResponse) {
  // A minute early, so that a slow request does not arrive too late.
  const renewAt = Date.now() + (login.expiresIn - 60) * 1000
  current = { token: login.accessToken, userId: login.userId, renewAt }
  writeMark(login.userId)
}

function end() {
  current = null
  writeMark(null)
  ended()
}

async function renew(): Promise<string> {
  const before = current?.userId
  const response = await reachServer(`${AUTH}/refresh`, { method: 'POST', credentials: 'include' })
  if (!response.ok) {
    const error = await toApiError(response)
    if (response.status === 401) end()
    throw error
  }
  const login: LoginResponse = await response.json()
  keepSession(login)
  // Somebody else signed in, in another tab. Nothing of the first person may stay on the screen.
  if (before !== undefined && before !== login.userId) window.location.reload()
  return login.accessToken
}

/** A token that works now. `isRefused` gets a new one although the old one looked fine. */
export async function freshToken(isRefused = false): Promise<string> {
  if (current && !isRefused && Date.now() < current.renewAt) return current.token
  renewing ??= renew().finally(() => {
    renewing = null
  })
  return renewing
}

/** Sends a request with a token that works, and once more if the server refuses it all the same. */
export async function sendSignedIn(
  send: (token: string) => Promise<Response>,
): Promise<Response> {
  const response = await send(await freshToken())
  return response.status === 401 ? send(await freshToken(true)) : response
}

export async function signOut() {
  const response = await reachServer(`${AUTH}/logout`, { method: 'POST', credentials: 'include' })
  if (!response.ok) throw await toApiError(response)
  current = null
  writeMark(null)
}

window.addEventListener('storage', (event) => {
  if (event.key !== SIGNED_IN || !current) return
  if (event.newValue === null) end()
  else if (event.newValue !== String(current.userId)) window.location.reload()
})
