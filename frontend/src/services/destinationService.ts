
import { apiRequest } from '../lib/api'
import type {
  DestinationSearchResult,
  PlaceSearchResult,
  SightPhoto,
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

/** Free photos of the sights in a town, by place ID. Finding them can take a few seconds. */
export function getSightPhotos(placeId: string, town: string, token: string) {
  return apiRequest<Record<string, SightPhoto>>(
    `/api/v1/destinations/photos?${new URLSearchParams({ placeId, town })}`,
    { token },
  )
}

/** Towns to offer while somebody is typing. */
export function suggestTowns(text: string, token: string) {
  return apiRequest<TownSuggestion[]>(
    `/api/v1/destinations/towns?text=${encodeURIComponent(text)}`,
    { token },
  )
}
