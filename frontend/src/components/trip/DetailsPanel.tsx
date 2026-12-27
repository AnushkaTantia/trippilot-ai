import { MapPin, Plus } from 'lucide-react'
import { useCallback, useState } from 'react'
import { Link } from 'react-router-dom'

import { useAuth } from '../../context/AuthContext'
import { useAction } from '../../hooks/useAction'
import { useLoad } from '../../hooks/useLoad'
import { dateRange, fromUtc, money, people } from '../../lib/format'
import { deleteTripActivity, getTripActivities } from '../../services/tripActivityService'
import type { Trip } from '../../types/trip'
import { Card, EmptyState, Loading, Problem, secondaryButton } from '../ui/basics'

/** Trips planned by TripPilot store the comfort in capitals; trips added by hand store a word. */
const STYLES: Record<string, string> = {
  BUDGET: 'Low cost',
  STANDARD: 'Standard',
  PREMIUM: 'Luxury',
}

function AddPlaces({ tripId }: { tripId: number }) {
  return (
    <Link to="/destinations" state={{ targetTripId: tripId }} className={secondaryButton}>
      <Plus aria-hidden className="size-5" />
      Add places
    </Link>
  )
}

function SavedPlaces({ tripId, canEdit }: { tripId: number; canEdit: boolean }) {
  const token = useAuth().token ?? ''
  const load = useCallback(() => getTripActivities(tripId, token), [tripId, token])
  const { data, error, reload } = useLoad(load)
  const action = useAction()
  const [removing, setRemoving] = useState<number | null>(null)

  if (!data) return error ? <Problem text={error} onRetry={reload} /> : <Loading />

  if (data.length === 0) {
    return (
      <EmptyState
        icon={MapPin}
        title="No saved places yet"
        text="Keep places you would like to see here, as ideas for the trip."
      >
        {canEdit && <AddPlaces tripId={tripId} />}
      </EmptyState>
    )
  }

  function remove(id: number) {
    setRemoving(id)
    void action.run(async () => {
      await deleteTripActivity(tripId, id, token)
      reload()
    })
  }

  return (
    <Card title="Saved places">
      <Problem text={action.error} />
      <ul className="divide-y divide-slate-100">
        {data.map((place) => (
          <li key={place.id} className="flex items-start gap-3 py-3">
            <MapPin aria-hidden className="mt-0.5 size-5 shrink-0 text-accent-700" />
            <div className="min-w-0 flex-1">
              <p className="font-medium text-slate-900">{place.name}</p>
              {place.formattedAddress && (
                <p className="text-sm text-slate-600">{place.formattedAddress}</p>
              )}
            </div>
            {canEdit && (
              <button
                type="button"
                aria-label={`Remove ${place.name}`}
                disabled={action.isBusy}
                onClick={() => remove(place.id)}
                className="shrink-0 rounded px-2 py-1 font-medium text-red-700 hover:underline disabled:opacity-50"
              >
                {action.isBusy && removing === place.id ? 'Removing...' : 'Remove'}
              </button>
            )}
          </li>
        ))}
      </ul>
      {canEdit && (
        <div className="mt-4">
          <AddPlaces tripId={tripId} />
        </div>
      )}
    </Card>
  )
}

function DetailsPanel({ trip, canEdit }: { trip: Trip; canEdit: boolean }) {
  const notes = trip.planningRequirements?.notes
  const facts: [string, string | null][] = [
    ['Dates', dateRange(trip.startDate, trip.endDate)],
    ['Travellers', people(trip.travelerCount)],
    ['Start', trip.origin],
    ['Budget', trip.estimatedBudget ? money(trip.estimatedBudget, trip.currency) : null],
    ['Style', trip.travelStyle && (STYLES[trip.travelStyle] ?? trip.travelStyle)],
    ['Notes', typeof notes === 'string' ? notes : null],
  ]

  return (
    <div className="space-y-5">
      <Card title="About this trip">
        <dl className="grid gap-x-8 gap-y-4 sm:grid-cols-2">
          {facts.map(([name, value]) => (
            <div key={name} className={name === 'Notes' ? 'sm:col-span-2' : ''}>
              <dt className="text-sm text-slate-600">{name}</dt>
              <dd className="whitespace-pre-wrap text-lg font-medium text-slate-900">
                {value || <span className="font-normal text-slate-500">Not set</span>}
              </dd>
            </div>
          ))}
        </dl>
        <p className="mt-6 border-t border-slate-100 pt-4 text-sm text-slate-600">
          Created {fromUtc(trip.createdAt)}, last changed {fromUtc(trip.updatedAt)}
        </p>
      </Card>
      <SavedPlaces tripId={trip.id} canEdit={canEdit} />
    </div>
  )
}

export default DetailsPanel
