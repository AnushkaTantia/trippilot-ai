import type { PlaceSearchResult } from '../types/destination'
import type { CreateTripActivityRequest } from '../types/tripActivity'

export function placeName(place: PlaceSearchResult): string {
  return place.name || place.formattedAddress?.split(',')[0] || 'Place without a name'
}

function providerOf(placeId: string): string {
  if (placeId.startsWith('osm-')) return 'OPENSTREETMAP'
  return placeId.startsWith('demo-') ? 'TRIPPILOT' : 'GEOAPIFY'
}

/** What is stored when someone saves a place with a trip. */
export function toActivity(place: PlaceSearchResult): CreateTripActivityRequest {
  return {
    provider: providerOf(place.placeId),
    providerPlaceId: place.placeId,
    name: placeName(place),
    formattedAddress: place.formattedAddress,
    city: place.city,
    state: place.state,
    country: place.country,
    latitude: place.latitude,
    longitude: place.longitude,
    categories: place.categories,
    sourceName: place.sourceName,
    attribution: place.attribution,
    license: place.license,
  }
}
