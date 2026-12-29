import { apiRequest } from '../lib/api'
import type { Traveller, TravellerDetails } from '../types/travellers'
import type { TripTravellers } from '../types/trip-details'

const MINE = '/api/v1/users/me/travellers'
const onTrip = (tripId: number) => `/api/v1/trips/${tripId}/travellers`

/** The form asks whether the person agrees. */
const body = (details: TravellerDetails) => JSON.stringify({ ...details, allowed: true })

export const getTravellers = (token: string) => apiRequest<Traveller[]>(MINE, { token })

export const addTraveller = (details: TravellerDetails, token: string) =>
  apiRequest<{ id: number }>(MINE, { method: 'POST', token, body: body(details) })

export const changeTraveller = (id: number, details: TravellerDetails, token: string) =>
  apiRequest<void>(`${MINE}/${id}`, { method: 'PUT', token, body: body(details) })

export const deleteTraveller = (id: number, token: string) =>
  apiRequest<void>(`${MINE}/${id}`, { method: 'DELETE', token })

export const getTripTravellers = (tripId: number, token: string) =>
  apiRequest<TripTravellers>(onTrip(tripId), { token })

export const addToTrip = (tripId: number, id: number, token: string) =>
  apiRequest<void>(`${onTrip(tripId)}/${id}`, { method: 'PUT', token })

export const removeFromTrip = (tripId: number, id: number, token: string) =>
  apiRequest<void>(`${onTrip(tripId)}/${id}`, { method: 'DELETE', token })
