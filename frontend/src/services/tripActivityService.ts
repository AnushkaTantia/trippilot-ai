
import { apiRequest } from '../lib/api'
import type {
  AddTripActivitiesRequest,
  TripActivity,
} from '../types/tripActivity'

export async function addTripActivities(
  tripId: number,
  request: AddTripActivitiesRequest,
  token: string,
): Promise<TripActivity[]> {
  return apiRequest<TripActivity[]>(`/api/v1/trips/${tripId}/activities`, {
    method: 'POST',
    token,
    body: JSON.stringify(request),
  })
}

export async function getTripActivities(
  tripId: number,
  token: string,
): Promise<TripActivity[]> {
  return apiRequest<TripActivity[]>(`/api/v1/trips/${tripId}/activities`, {
    method: 'GET',
    token,
  })
}

export async function deleteTripActivity(
  tripId: number,
  activityId: number,
  token: string,
): Promise<void> {
  return apiRequest<void>(
    `/api/v1/trips/${tripId}/activities/${activityId}`,
    {
      method: 'DELETE',
      token,
    },
  )
}
