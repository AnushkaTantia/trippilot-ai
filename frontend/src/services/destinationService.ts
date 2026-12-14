
import { apiRequest } from '../lib/api'
import type {
  DestinationSearchResult,
  PlaceSearchResult,
} from '../types/destination'

export async function searchDestinations(
  query: string,
  token: string,
): Promise<DestinationSearchResult[]> {
  return apiRequest<DestinationSearchResult[]>(
    `/api/destinations/search?query=${encodeURIComponent(query)}`,
    {
      method: 'GET',
      token,
    },
  )
}

export async function searchPlaces(
  placeId: string,
  token: string,
): Promise<PlaceSearchResult[]> {
  return apiRequest<PlaceSearchResult[]>(
    `/api/destinations/places?placeId=${encodeURIComponent(placeId)}`,
    {
      method: 'GET',
      token,
    },
  )
}
