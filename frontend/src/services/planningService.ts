import { apiRequest } from '../lib/api'
import { postForEvents } from '../lib/eventStream'
import type {
  Choices,
  GuestPlan,
  PlanningSession,
  PlanningSummary,
  PlanRequest,
  PlanStep,
  TripOptions,
  TripPlaces,
  TripPlan,
} from '../types/planning'

const BASE = '/api/v1/planning'
const guestPlan = (key: string) => `${BASE}/guest-plans/${encodeURIComponent(key)}`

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

type OnStep = (step: PlanStep) => void

/** Making a plan can take a while, so the server says what it is doing. */
async function makePlan<T>(path: string, body: PlanRequest, onStep: OnStep, token?: string) {
  let made: T | undefined
  await postForEvents(path, {
    token,
    body,
    onEvent: (name, data) => {
      if (name === 'step') onStep(data as PlanStep)
      if (name === 'done') made = JSON.parse(data) as T
    },
  })
  return made as T
}

export function planFromForm(request: PlanRequest, token: string, onStep: OnStep) {
  return makePlan<PlanningSession>(`${BASE}/plans`, request, onStep, token)
}

/** Plans without an account. */
export function planAsGuest(request: PlanRequest, onStep: OnStep) {
  return makePlan<GuestPlan>(`${BASE}/guest-plans`, request, onStep)
}

export function getGuestPlan(key: string) {
  return apiRequest<GuestPlan>(guestPlan(key))
}

/** What people can choose instead of what is in the plan */
export function getGuestOptions(key: string) {
  return apiRequest<TripOptions>(`${guestPlan(key)}/options`)
}

/** What people can add to their days */
export function getGuestPlaces(key: string) {
  return apiRequest<TripPlaces>(`${guestPlan(key)}/places`)
}

export function chooseAsGuest(key: string, choices: Choices) {
  return apiRequest<GuestPlan>(`${guestPlan(key)}/choices`, {
    method: 'PUT',
    body: JSON.stringify(choices),
  })
}

export function getOptions(sessionId: number, token: string) {
  return apiRequest<TripOptions>(`${BASE}/sessions/${sessionId}/options`, { token })
}

export function getPlaces(sessionId: number, token: string) {
  return apiRequest<TripPlaces>(`${BASE}/sessions/${sessionId}/places`, { token })
}

export function choose(sessionId: number, choices: Choices, token: string) {
  return apiRequest<PlanningSession>(`${BASE}/sessions/${sessionId}/choices`, {
    method: 'PUT',
    token,
    body: JSON.stringify(choices),
  })
}

/** Moves a plan that was made without an account into the account. */
export function claimGuestPlan(key: string, token: string) {
  return apiRequest<PlanningSession>(
    `${guestPlan(key)}/claim`,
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

/** Sends a message and reads the reply as it is produced. */
export function sendMessage(
  sessionId: number,
  content: string,
  token: string,
  handlers: ReplyHandlers,
  signal: AbortSignal,
): Promise<void> {
  return postForEvents(`${BASE}/sessions/${sessionId}/messages`, {
    token,
    body: { content },
    signal,
    onEvent: (name, data) => {
      if (name === 'status') handlers.onStatus(data)
      if (name === 'plan') handlers.onPlan(JSON.parse(data) as TripPlan)
      if (name === 'message') handlers.onMessage(data)
    },
  })
}
