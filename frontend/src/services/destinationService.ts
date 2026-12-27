
import { apiRequest } from '../lib/api'
import type {
  DestinationSearchResult,
  PlaceSearchResult,
  Sight,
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

/** The server looks up at most this many photos at once. */
const MAX_SIGHTS = 100

/** Free photos of sights in or near a town, by the id of the sight. Can take a few seconds. */
export async function getSightPhotos(town: string, sights: Sight[], token: string) {
  if (sights.length === 0) return {}
  return apiRequest<Record<string, SightPhoto>>('/api/v1/destinations/photos', {
    method: 'POST',
    token,
    body: JSON.stringify({ town, sights: sights.slice(0, MAX_SIGHTS) }),
  })
}

/** Towns to offer while somebody is typing. */
export function suggestTowns(text: string, token: string) {
  return apiRequest<TownSuggestion[]>(
    `/api/v1/destinations/towns?text=${encodeURIComponent(text)}`,
    { token },
  )
}
