
export interface CreateTripActivityRequest {
  provider: string
  providerPlaceId: string
  name: string
  formattedAddress: string | null
  city: string | null
  state: string | null
  country: string | null
  latitude: number | null
  longitude: number | null
  categories: string[]
  sourceName: string | null
  attribution: string | null
  license: string | null
}

export interface AddTripActivitiesRequest {
  activities: CreateTripActivityRequest[]
}

export interface TripActivity {
  id: number
  tripId: number
  provider: string
  providerPlaceId: string
  name: string
  formattedAddress: string | null
  city: string | null
  state: string | null
  country: string | null
  latitude: number | null
  longitude: number | null
  categories: string[]
  sourceName: string | null
  attribution: string | null
  license: string | null
  sortOrder: number
  createdAt: string
  updatedAt: string
}
