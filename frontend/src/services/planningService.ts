import { API_BASE_URL, apiRequest, reachServer, toApiError } from '../lib/api'
import type {
  GuestPlan,
  PlanningSession,
  PlanningSummary,
  PlanRequest,
  TripPlan,
} from '../types/planning'

const BASE = '/api/v1/planning'

export function getPlannerStatus(token: string) {
  return apiRequest<{ aiEnabled: boolean }>(`${BASE}/status`, { token })
}

export function getSessions(token: string) {
  return apiRequest<PlanningSummary[]>(`${BASE}/sessions`, { token })
}

export function getSession(id: number, token: string) {
  return apiRequest<PlanningSession>(`${BASE}/sessions/${id}`, { token })
}

export function startSession(content: string, token: string) {
  return apiRequest<PlanningSummary>(`${BASE}/sessions`, {
    method: 'POST',
    token,
    body: JSON.stringify({ content }),
  })
}

export function planFromForm(request: PlanRequest, token: string) {
  return apiRequest<PlanningSession>(`${BASE}/plans`, {
    method: 'POST',
    token,
    body: JSON.stringify(request),
  })
}

/** Plans without an account. */
export function planAsGuest(request: PlanRequest) {
  return apiRequest<GuestPlan>(`${BASE}/guest-plans`, {
    method: 'POST',
    body: JSON.stringify(request),
  })
}

export function getGuestPlan(key: string) {
  return apiRequest<GuestPlan>(`${BASE}/guest-plans/${encodeURIComponent(key)}`)
}

/** Moves a plan that was made without an account into the account. */
export function claimGuestPlan(key: string, token: string) {
  return apiRequest<PlanningSession>(
    `${BASE}/guest-plans/${encodeURIComponent(key)}/claim`,
    { method: 'POST', token },
  )
}

export function approvePlan(sessionId: number, token: string) {
  return apiRequest<{ tripId: number }>(
    `${BASE}/sessions/${sessionId}/approve`,
    { method: 'POST', token },
  )
}

export function changeTrip(tripId: number, token: string) {
  return apiRequest<PlanningSession>(`${BASE}/trips/${tripId}/sessions`, {
    method: 'POST',
    token,
  })
}

export function refreshPrices(tripId: number, token: string) {
  return apiRequest<void>(`${BASE}/trips/${tripId}/refresh-prices`, {
    method: 'POST',
    token,
  })
}

interface ReplyHandlers {
  onStatus: (text: string) => void
  onPlan: (plan: TripPlan) => void
  onMessage: (text: string) => void
}

/**
 * Sends a message and reads the reply as it is produced. EventSource cannot send a login token or a
 * body, so the server-sent events are read from a normal request.
 */
export async function sendMessage(
  sessionId: number,
  content: string,
  token: string,
  handlers: ReplyHandlers,
  signal: AbortSignal,
): Promise<void> {
  const response = await reachServer(
    `${API_BASE_URL}${BASE}/sessions/${sessionId}/messages`,
    {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Accept: 'text/event-stream, application/problem+json',
        Authorization: `Bearer ${token}`,
      },
      body: JSON.stringify({ content }),
      signal,
    },
  )

  if (!response.ok || !response.body) {
    throw await toApiError(response, true)
  }

  const reader = response.body.pipeThrough(new TextDecoderStream()).getReader()
  let buffer = ''
  let finished = false

  while (true) {
    const { done, value } = await reader.read()
    if (done) break
    buffer += value

    // Events are separated by an empty line; the last piece may be incomplete.
    const events = buffer.split('\n\n')
    buffer = events.pop() ?? ''

    for (const event of events) {
      const lines = event.split('\n')
      const name = lines.find((line) => line.startsWith('event:'))?.slice(6).trim()
      const data = lines
        .filter((line) => line.startsWith('data:'))
        .map((line) => line.slice(5))
        .join('\n')

      if (name === 'status') handlers.onStatus(data)
      if (name === 'plan') handlers.onPlan(JSON.parse(data) as TripPlan)
      if (name === 'message') handlers.onMessage(data)
      if (name === 'error') throw new Error(data)
      if (name === 'done') finished = true
    }
  }

  if (!finished) {
    throw new Error('The connection was lost. Reload the page to see the reply.')
  }
}
