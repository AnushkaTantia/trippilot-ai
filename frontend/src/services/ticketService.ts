import { apiFile, apiRequest } from '../lib/api'
import type { TicketFile } from '../types/trip-details'

const files = (tripId: number) => `/api/v1/trips/${tripId}/files`

export const getTicketFiles = (tripId: number, token: string) =>
  apiRequest<TicketFile[]>(files(tripId), { token })

export function addTicketFile(
  tripId: number,
  { content, name, bookingId }: { content: Blob; name: string; bookingId: number | null },
  token: string,
) {
  const form = new FormData()
  form.append('file', content, name)
  if (bookingId !== null) form.append('bookingId', String(bookingId))
  return apiRequest<{ id: number }>(files(tripId), { method: 'POST', token, body: form })
}

export const openTicketFile = (tripId: number, id: number, token: string) =>
  apiFile(`${files(tripId)}/${id}`, token)

export const deleteTicketFile = (tripId: number, id: number, token: string) =>
  apiRequest<void>(`${files(tripId)}/${id}`, { method: 'DELETE', token })
