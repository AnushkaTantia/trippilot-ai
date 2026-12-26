
import { apiRequest } from '../lib/api'
import type {
  DestinationSearchResult,
  PlaceSearchResult,
  TownSuggestion,
} from '../types/destination'

export async function searchDestinations(
  query: string,
  token: string,
): Promise<DestinationSearchResult[]> {
  return apiRequest<DestinationSearchResult[]>(
    `/api/v1/destinations/search?query=${encodeURIComponent(query)}`,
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
    `/api/v1/destinations/places?placeId=${encodeURIComponent(placeId)}`,
    {
      method: 'GET',
      token,
    },
  )
}

/** Towns to offer while somebody is typing. */
export function suggestTowns(text: string, token: string) {
  return apiRequest<TownSuggestion[]>(
    `/api/v1/destinations/towns?text=${encodeURIComponent(text)}`,
    { token },
  )
}
