
import { useCallback, useEffect, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'

import { useAuth } from '../context/AuthContext'
import { getTripById, updateTrip } from '../services/tripService'
import TripForm from '../components/trips/TripForm'
import { tripToFormValues } from '../components/trips/tripFormValues'

import type { Trip } from '../types/trip'

function EditTripPage() {
  const { tripId } = useParams()
  const { token } = useAuth()
  const navigate = useNavigate()

  const [trip, setTrip] = useState<Trip | null>(null)
  const [isLoading, setIsLoading] = useState(true)
  const [isSubmitting, setIsSubmitting] = useState(false)
  const [error, setError] = useState<string | null>(null)

  useEffect(() => {
    let cancelled = false

    async function loadTrip() {
      if (!token || !tripId || !/^\d+$/.test(tripId)) {
        setError('Invalid trip ID or unavailable session.')
        setIsLoading(false)
        return
      }

      try {
        setIsLoading(true)
        setError(null)

        const data = await getTripById(Number(tripId), token)

        if (!cancelled) {
          setTrip(data)
        }
      } catch (err) {
        if (!cancelled) {
          setError(
            err instanceof Error
              ? err.message
              : 'Unable to load trip details.',
          )
        }
      } finally {
        if (!cancelled) {
          setIsLoading(false)
        }
      }
    }

    void loadTrip()

    return () => {
      cancelled = true
    }
  }, [tripId, token])

  const handleUpdate = useCallback(async (request: Parameters<typeof updateTrip>[1]) => {
    if (!token || !tripId) {
      throw new Error('Your session or trip information is unavailable.')
    }

    setIsSubmitting(true)

    try {
      const updatedTrip = await updateTrip(Number(tripId), request, token)

      navigate(`/trips/${updatedTrip.id}`, {
        replace: true,
        state: { successMessage: 'Your trip has been updated.' },
      })
    } finally {
      setIsSubmitting(false)
    }
  }, [token, tripId, navigate])

  if (isLoading) {
    return (
      <div className="mx-auto max-w-4xl rounded-2xl border border-slate-200 bg-white py-20 text-center">
        <p className="text-sm text-slate-500">Loading trip information...</p>
      </div>
    )
  }

  if (error || !trip) {
    return (
      <div className="mx-auto max-w-4xl">
        <Link
          to="/trips"
          className="text-sm font-semibold text-sky-700 hover:text-sky-900"
        >
          ← Back to My Trips
        </Link>

        <div
          role="alert"
          className="mt-6 rounded-xl border border-red-200 bg-red-50 p-5 text-sm text-red-700"
        >
          {error ?? 'Trip not found.'}
        </div>
      </div>
    )
  }

  return (
    <div className="mx-auto max-w-4xl space-y-8">
      <div>
        <Link
          to={`/trips/${trip.id}`}
          className="text-sm font-semibold text-sky-700 hover:text-sky-900"
        >
          ← Back to trip details
        </Link>

        <p className="mt-6 text-sm font-medium text-sky-600">
          UPDATE YOUR JOURNEY
        </p>

        <h1 className="mt-2 text-3xl font-bold tracking-tight text-slate-900">
          Edit trip
        </h1>

        <p className="mt-2 text-slate-500">
          Update the information and preferences for {trip.title}.
        </p>
      </div>

      <TripForm
        initialValues={tripToFormValues(trip)}
        submitLabel="Save changes"
        submittingLabel="Saving changes..."
        isSubmitting={isSubmitting}
        onSubmit={handleUpdate}
      />

      <Link
        to={`/trips/${trip.id}`}
        className="inline-block text-sm font-medium text-slate-500 hover:text-slate-800"
      >
        Cancel and discard changes
      </Link>
    </div>
  )
}

export default EditTripPage
