
export interface Trip {
  id: number
  userId: number
  title: string
  destination: string
  country: string | null
  origin: string | null
  startDate: string
  endDate: string
  travelerCount: number
  estimatedBudget: number | null
  currency: string | null
  travelStyle: string | null
  status: string
  planningRequirements: Record<string, unknown> | null
  createdAt: string
  updatedAt: string
}

export interface CreateTripRequest {
  title: string
  destination: string
  country: string | null
  origin: string | null
  startDate: string
  endDate: string
  travelerCount: number
  estimatedBudget: number | null
  currency: string | null
  travelStyle: string | null
  planningRequirements: Record<string, unknown> | null
}
