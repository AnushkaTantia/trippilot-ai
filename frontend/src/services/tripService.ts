
import { apiRequest } from '../lib/api'
import type { Trip } from '../types/trip'
import type { CreateTripRequest } from '../types/trip'

export async function getMyTrips(token: string): Promise<Trip[]> {
  return apiRequest<Trip[]>('/api/v1/trips', {
    method: 'GET',
    token,
  })
}

export async function getTripById(
  tripId: number,
  token: string,
): Promise<Trip> {
  return apiRequest<Trip>(`/api/v1/trips/${tripId}`, {
    method: 'GET',
    token,
  })
}

export async function createTrip(
  request: CreateTripRequest,
  token: string,
): Promise<Trip> {
  return apiRequest<Trip>('/api/v1/trips', {
    method: 'POST',
    token,
    body: JSON.stringify(request),
  })
}


export async function updateTrip(
  tripId: number,
  request: CreateTripRequest,
  token: string,
): Promise<Trip> {
  return apiRequest<Trip>(`/api/v1/trips/${tripId}`, {
    method: 'PUT',
    token,
    body: JSON.stringify(request),
  })
}

export async function deleteTrip(
  tripId: number,
  token: string,
): Promise<void> {
  return apiRequest<void>(`/api/v1/trips/${tripId}`, {
    method: 'DELETE',
    token,
  })
}
