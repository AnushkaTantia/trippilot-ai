
export interface DestinationSearchResult {
  placeId: string
  name: string | null
  city: string | null
  state: string | null
  country: string | null
  formattedAddress: string | null
  latitude: number | null
  longitude: number | null
}

export interface PlaceSearchResult {
  placeId: string
  name: string | null
  city: string | null
  state: string | null
  country: string | null
  formattedAddress: string | null
  latitude: number | null
  longitude: number | null
  distanceMeters: number | null
  categories: string[]
  sourceName: string | null
  attribution: string | null
  license: string | null
}

export interface TownSuggestion {
  name: string
  fullName: string
}

/** A free photo of a sight, and what its licence asks us to show with it */
export interface SightPhoto {
  url: string
  page: string | null
  author: string
  license: string
  licenseUrl: string | null
}
