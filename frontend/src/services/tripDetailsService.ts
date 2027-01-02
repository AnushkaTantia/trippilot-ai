import { apiRequest, NOTIFICATION_BASE_URL } from '../lib/api'
import type {
  BookingOverview,
  Checkout,
  Comment,
  Disruption,
  Expenses,
  Itinerary,
  Member,
  Newcomer,
  Notification,
  OwnBooking,
  OwnBookingList,
  Preferences,
  Votes,
} from '../types/trip-details'

const trip = (id: number) => `/api/v1/trips/${id}`

function post<T = void>(path: string, token: string, body?: unknown) {
  return apiRequest<T>(path, {
    method: 'POST',
    token,
    body: body === undefined ? undefined : JSON.stringify(body),
  })
}

function put(path: string, token: string, body: unknown) {
  return apiRequest<void>(path, {
    method: 'PUT',
    token,
    body: JSON.stringify(body),
  })
}

const remove = (path: string, token: string) =>
  apiRequest<void>(path, { method: 'DELETE', token })

export const getItinerary = (id: number, token: string) =>
  apiRequest<Itinerary | undefined>(`${trip(id)}/itinerary`, { token })

// Booking on the real websites
export const getOwnBookings = (id: number, token: string) =>
  apiRequest<OwnBookingList>(`${trip(id)}/own-bookings`, { token })

export const saveOwnBooking = (
  id: number,
  offerId: number,
  booking: Pick<OwnBooking, 'reference' | 'amount' | 'ticketStatus'>,
  token: string,
) => put(`${trip(id)}/own-bookings/offers/${offerId}`, token, booking)

export const removeOwnBooking = (id: number, bookingId: number, token: string) =>
  remove(`${trip(id)}/own-bookings/${bookingId}`, token)

export const cancelOwnBooking = (id: number, bookingId: number, refund: number, token: string) =>
  post(`${trip(id)}/own-bookings/${bookingId}/cancel`, token, { refund })

// Demo booking
export const getBooking = (id: number, token: string) =>
  apiRequest<BookingOverview>(`${trip(id)}/booking`, { token })

export const startCheckout = (id: number, key: string, token: string) =>
  apiRequest<Checkout>(`${trip(id)}/checkouts`, {
    method: 'POST',
    token,
    headers: { 'Idempotency-Key': key },
  })

export const confirmPayment = (
  checkoutId: number,
  payment: { paymentId: string; signature?: string },
  token: string,
) => post<Checkout>(`/api/v1/checkouts/${checkoutId}/payment`, token, payment)

/** The refund is what was on the screen. The server refuses if it has changed since then. */
export const cancelCheckout = (checkoutId: number, refund: number, token: string) =>
  post<Checkout>(`/api/v1/checkouts/${checkoutId}/cancel`, token, { refund })

export const cancelBooking = (checkoutId: number, bookingId: number, refund: number, token: string) =>
  post<Checkout>(`/api/v1/checkouts/${checkoutId}/bookings/${bookingId}/cancel`, token, { refund })

// Trip manager
export const getDisruptions = (id: number, token: string) =>
  apiRequest<Disruption[]>(`${trip(id)}/disruptions`, { token })

export const answerDisruption = (
  id: number,
  disruptionId: number,
  answer: 'approve' | 'dismiss',
  token: string,
) => post(`${trip(id)}/disruptions/${disruptionId}/${answer}`, token)

// Group
export const getMembers = (id: number, token: string) =>
  apiRequest<Member[]>(`${trip(id)}/members`, { token })

export const removeMember = (id: number, userId: number, token: string) =>
  remove(`${trip(id)}/members/${userId}`, token)

export const saveWishes = (
  id: number,
  wishes: { preferences: string | null; personalBudget: number | null },
  token: string,
) => put(`${trip(id)}/members/me`, token, wishes)

export const inviteMember = (id: number, role: string, token: string) =>
  post<{ token: string }>(`${trip(id)}/invitations`, token, { role })

export const getInvitation = (invitation: string, token: string) =>
  apiRequest<{ tripId: number; tripTitle: string; role: string }>(
    `/api/v1/invitations/${encodeURIComponent(invitation)}`,
    { token },
  )

export const acceptInvitation = (invitation: string, token: string) =>
  post<{ tripId: number }>(
    `/api/v1/invitations/${encodeURIComponent(invitation)}/accept`,
    token,
  )

export const getComments = (id: number, token: string) =>
  apiRequest<Comment[]>(`${trip(id)}/comments`, { token })

export const addComment = (id: number, text: string, token: string) =>
  post(`${trip(id)}/comments`, token, { text })

export const getVotes = (id: number, token: string) =>
  apiRequest<Votes[]>(`${trip(id)}/votes`, { token })

export const vote = (
  id: number,
  itemId: number,
  value: number,
  token: string,
) => put(`${trip(id)}/items/${itemId}/vote`, token, { value })

// Costs
export const getExpenses = (id: number, token: string) =>
  apiRequest<Expenses>(`${trip(id)}/expenses`, { token })

export const addExpense = (
  id: number,
  expense: { title: string; amount: number; sharedBy: number[] },
  token: string,
) => post(`${trip(id)}/expenses`, token, expense)

export const deleteExpense = (id: number, expenseId: number, token: string) =>
  remove(`${trip(id)}/expenses/${expenseId}`, token)

export const getNewcomers = (id: number, token: string) =>
  apiRequest<Newcomer[]>(`${trip(id)}/newcomers`, { token })

/** Shares exactly these earlier costs with somebody who joined later, and no others. */
export const shareEarlierCosts = (id: number, userId: number, shared: number[], token: string) =>
  put(`${trip(id)}/newcomers/${userId}/earlier-costs`, token, { shared })

// Account
export const getPreferences = (token: string) =>
  apiRequest<Preferences>('/api/v1/users/me/preferences', { token })

export const savePreferences = (preferences: Preferences, token: string) =>
  put('/api/v1/users/me/preferences', token, preferences)

export const getNotifications = (token: string) =>
  apiRequest<Notification[]>('/api/v1/notifications', {
    token,
    baseUrl: NOTIFICATION_BASE_URL,
  })

export const markNotificationsRead = (token: string) =>
  apiRequest<void>('/api/v1/notifications/read', {
    method: 'POST',
    token,
    baseUrl: NOTIFICATION_BASE_URL,
  })
