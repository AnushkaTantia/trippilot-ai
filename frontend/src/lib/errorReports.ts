import { ApiError } from './api'
import { API_BASE_URL } from './http'

const MOST = 5
const reported = new Set<string>()

/** Happens when a new version was published while the site was open: the old files are gone. */
export const isOldVersion = (error: Error) =>
  /dynamically imported module|importing a module script|unable to preload/i.test(error.message)

/** Keys in the address open plans and trips, so they stay here. */
const pageName = () =>
  window.location.pathname.replace(/^(\/join|\/plan\/guest)\/.+/, '$1/…').replace(/\d+/g, '…')

/** Tells us about a mistake in TripPilot itself, so that we can repair it. Never shows or throws anything. */
export function reportError(error: unknown) {
  // People have seen these already, and the server knows its own mistakes.
  if (!import.meta.env.PROD || !(error instanceof Error) || error instanceof ApiError) return
  if (error.name === 'AbortError' || isOldVersion(error)) return
  const stack = error.stack ?? ''
  const message = `${error.name}: ${error.message}`
  const isFromExtension = stack.includes('-extension://')
  if (isFromExtension || reported.has(message) || reported.size >= MOST) return
  reported.add(message)

  void fetch(`${API_BASE_URL}/api/v1/support/errors`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    keepalive: true,
    body: JSON.stringify({
      message: message.slice(0, 500),
      stack: stack.slice(0, 4000),
      page: pageName().slice(0, 200),
    }),
  }).catch(() => undefined)
}

/** For mistakes outside of a page that is being drawn, such as in a click. */
export function listenForErrors() {
  window.addEventListener('error', ({ error }) => reportError(error))
  window.addEventListener('unhandledrejection', ({ reason }) => reportError(reason))
}
