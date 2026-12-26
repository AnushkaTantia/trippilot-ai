
import { useState } from 'react'
import { Link, useLocation, useNavigate } from 'react-router-dom'

import { useAuth } from '../context/AuthContext'
import { createTrip } from '../services/tripService'
import { addTripActivities } from '../services/tripActivityService'
import TripForm from '../components/trips/TripForm'
import { emptyTripForm } from '../components/trips/tripFormValues'

import type { CreateTripRequest } from '../types/trip'
import type { PlaceSearchResult } from '../types/destination'
import type { AddTripActivitiesRequest } from '../types/tripActivity'

interface CreateTripLocationState {
  selectedPlaces?: PlaceSearchResult[]
}

function CreateTripPage() {
  const { token } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()

  const navigationState =
    location.state as CreateTripLocationState | null

  const selectedPlaces = navigationState?.selectedPlaces ?? []

  const [isSubmitting, setIsSubmitting] = useState(false)
  const [error, setError] = useState<string | null>(null)

  async function handleCreate(request: CreateTripRequest) {
    if (!token) {
      throw new Error('Your session has expired. Please sign in again.')
    }

    setIsSubmitting(true)
    setError(null)

    try {
      const createdTrip = await createTrip(request, token)

      let successMessage = 'Your trip has been created.'
      let warningMessage: string | undefined

      if (selectedPlaces.length > 0) {
        const activityRequest: AddTripActivitiesRequest = {
          activities: selectedPlaces.map((place) => ({
            provider: 'GEOAPIFY',
            providerPlaceId: place.placeId,
            name:
              place.name?.trim() ||
              place.formattedAddress?.trim() ||
              `Place ${place.placeId}`,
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
          })),
        }

        try {
          const savedActivities = await addTripActivities(
            createdTrip.id,
            activityRequest,
            token,
          )

          successMessage =
            `Your trip has been created and ${savedActivities.length} attraction(s) added.`
        } catch (activityError) {
          warningMessage =
            activityError instanceof Error
              ? `Your trip was created, but the selected attractions could not be saved: ${activityError.message}`
              : 'Your trip was created, but the selected attractions could not be saved.'
        }
      }

      navigate(`/trips/${createdTrip.id}`, {
        replace: true,
        state: {
          successMessage,
          warningMessage,
        },
      })
    } catch (err) {
      throw err instanceof Error
        ? err
        : new Error('Unable to create your trip.')
    } finally {
      setIsSubmitting(false)
    }
  }

  return (
    <div className="mx-auto max-w-4xl space-y-8">
      <div>
        <Link
          to="/trips"
          className="text-sm font-semibold text-sky-700 hover:text-sky-900"
        >
          ← Back to My Trips
        </Link>

        <p className="mt-6 text-sm font-medium text-sky-600">
          START PLANNING
        </p>

        <h1 className="mt-2 text-3xl font-bold tracking-tight text-slate-900">
          Create a new trip
        </h1>

        <p className="mt-2 text-slate-500">
          Tell us about your journey. You can refine your travel plans later.
        </p>
      </div>

      {selectedPlaces.length > 0 && (
        <div className="rounded-2xl border border-sky-200 bg-sky-50 p-5">
          <h2 className="font-semibold text-sky-900">
            Selected attractions
          </h2>

          <p className="mt-1 text-sm text-sky-700">
            {selectedPlaces.length} attraction(s) will be added after your trip
            is created.
          </p>

          <ul className="mt-3 space-y-1 text-sm text-sky-800">
            {selectedPlaces.map((place) => (
              <li key={place.placeId}>
                • {place.name || place.formattedAddress || place.placeId}
              </li>
            ))}
          </ul>
        </div>
      )}

      {error && (
        <div
          role="alert"
          className="rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-700"
        >
          {error}
        </div>
      )}

      <TripForm
        initialValues={emptyTripForm}
        submitLabel="Create trip"
        submittingLabel="Creating trip..."
        isSubmitting={isSubmitting}
        onSubmit={handleCreate}
      />

      <div>
        <Link
          to="/trips"
          className="text-sm font-medium text-slate-500 hover:text-slate-800"
        >
          Cancel and return to My Trips
        </Link>
      </div>
    </div>
  )
}

export default CreateTripPage
