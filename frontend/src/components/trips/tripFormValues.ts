export interface TripFormValues {
  title: string
  destination: string
  country: string
  origin: string
  startDate: string
  endDate: string
  travelerCount: string
  estimatedBudget: string
  currency: string
  travelStyle: string
  requirements: string
}

export const emptyTripForm: TripFormValues = {
  title: '',
  destination: '',
  country: 'India',
  origin: '',
  startDate: '',
  endDate: '',
  travelerCount: '1',
  estimatedBudget: '',
  currency: 'INR',
  travelStyle: '',
  requirements: '',
}

export function tripToFormValues(
  trip: {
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
  },
): TripFormValues {
  const savedNotes = trip.planningRequirements?.notes

  return {
    title: trip.title,
    destination: trip.destination,
    country: trip.country ?? '',
    origin: trip.origin ?? '',
    startDate: trip.startDate,
    endDate: trip.endDate,
    travelerCount: String(trip.travelerCount),
    estimatedBudget:
      trip.estimatedBudget == null ? '' : String(trip.estimatedBudget),
    currency: trip.currency ?? 'INR',
    travelStyle: trip.travelStyle ?? '',
    requirements:
      typeof savedNotes === 'string' ? savedNotes : '',
  }
}
