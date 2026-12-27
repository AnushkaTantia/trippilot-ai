import { useCallback, useEffect, useState } from 'react'
import { Link, useLocation, useNavigate, useParams } from 'react-router-dom'

import BookingPanel from '../components/trip/BookingPanel'
import DisruptionPanel from '../components/trip/DisruptionPanel'
import ExpensesPanel from '../components/trip/ExpensesPanel'
import GroupPanel from '../components/trip/GroupPanel'
import ItineraryPanel from '../components/trip/ItineraryPanel'
import ConfirmDialog from '../components/ui/ConfirmDialog'
import { useAuth } from '../context/AuthContext'
import { useLoad } from '../hooks/useLoad'
import { fromUtc } from '../lib/format'
import { getMembers } from '../services/tripDetailsService'
import { deleteTrip, getTripById } from '../services/tripService'
import { deleteTripActivity, getTripActivities } from '../services/tripActivityService'
import type { TripActivity } from '../types/tripActivity'
import type { Trip } from '../types/trip'

function formatDate(date: string) {
  const [year, month, day] = date.split('-').map(Number)

  return new Intl.DateTimeFormat('en-IN', {
    day: 'numeric',
    month: 'long',
    year: 'numeric',
  }).format(new Date(year, month - 1, day))
}

function formatBudget(trip: Trip) {
  if (trip.estimatedBudget == null) return 'Not specified'

  return new Intl.NumberFormat('en-IN', {
    style: 'currency',
    currency: trip.currency || 'INR',
    maximumFractionDigits: 0,
  }).format(trip.estimatedBudget)
}

const TABS = ['Plan', 'Booking', 'Group', 'Costs', 'Details'] as const
type Tab = (typeof TABS)[number]

interface TripDetailsNavigationState {
  successMessage?: string
  warningMessage?: string
}

function TripDetailsPage() {
  const { tripId } = useParams()
  const { token } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()

  const navigationState = location.state as TripDetailsNavigationState | null

  const [trip, setTrip] = useState<Trip | null>(null)
  const [tab, setTab] = useState<Tab>('Plan')
  const [planVersion, setPlanVersion] = useState(0)
  const [isLoading, setIsLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)
  const [isDeleteDialogOpen, setIsDeleteDialogOpen] = useState(false)
  const [isDeleting, setIsDeleting] = useState(false)
  const [deleteError, setDeleteError] = useState<string | null>(null)

  const loadMembers = useCallback(
    () => getMembers(Number(tripId), token ?? ''),
    [tripId, token],
  )
  const members = useLoad(loadMembers)
  const role = members.data?.find((member) => member.you)?.role
  const canEdit = role === 'OWNER' || role === 'EDITOR'

  const [activities, setActivities] = useState<TripActivity[]>([])
  const [isLoadingActivities, setIsLoadingActivities] = useState(true)
  const [activitiesError, setActivitiesError] = useState<string | null>(null)
  const [deletingActivityId, setDeletingActivityId] = useState<number | null>(null)
  const [activityActionError, setActivityActionError] = useState<string | null>(null)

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

  useEffect(() => {
    let cancelled = false

    async function loadActivities() {
      if (!token || !tripId || !/^\d+$/.test(tripId)) {
        setActivities([])
        setIsLoadingActivities(false)
        return
      }

      try {
        setIsLoadingActivities(true)
        setActivitiesError(null)

        const data = await getTripActivities(Number(tripId), token)

        if (!cancelled) {
          setActivities(data)
        }
      } catch (err) {
        if (!cancelled) {
          setActivitiesError(
            err instanceof Error
              ? err.message
              : 'Unable to load saved attractions.',
          )
        }
      } finally {
        if (!cancelled) {
          setIsLoadingActivities(false)
        }
      }
    }

    void loadActivities()

    return () => {
      cancelled = true
    }
  }, [tripId, token])

  // The page keeps showing the old details if this fails.
  const refreshTrip = useCallback(() => {
    if (!token) return
    getTripById(Number(tripId), token).then(setTrip, () => undefined)
  }, [tripId, token])

  async function handleDeleteActivity(activityId: number) {
    if (!token || !trip) return

    try {
      setDeletingActivityId(activityId)
      setActivityActionError(null)

      await deleteTripActivity(trip.id, activityId, token)

      setActivities((currentActivities) =>
        currentActivities.filter((activity) => activity.id !== activityId),
      )
    } catch (err) {
      setActivityActionError(
        err instanceof Error
          ? err.message
          : 'Unable to remove this attraction. Please try again.',
      )
    } finally {
      setDeletingActivityId(null)
    }
  }

  async function handleDeleteTrip() {
    if (!token || !trip) return

    try {
      setIsDeleting(true)
      setDeleteError(null)

      await deleteTrip(trip.id, token)

      navigate('/trips', { replace: true })
    } catch (err) {
      setDeleteError(
        err instanceof Error
          ? err.message
          : 'Unable to delete this trip. Please try again.',
      )
    } finally {
      setIsDeleting(false)
    }
  }

  if (isLoading) {
    return (
      <div className="mx-auto max-w-5xl rounded-2xl border border-slate-200 bg-white py-24 text-center">
        <p className="text-sm text-slate-500">Loading trip details...</p>
      </div>
    )
  }

  if (error || !trip) {
    return (
      <div className="mx-auto max-w-5xl">
        <Link
          to="/trips"
          className="text-sm font-semibold text-sky-700 hover:text-sky-900"
        >
          ← Back to My Trips
        </Link>

        <div
          role="alert"
          className="mt-6 rounded-2xl border border-red-200 bg-red-50 p-8"
        >
          <h1 className="text-lg font-semibold text-red-900">
            Unable to open this trip
          </h1>
          <p className="mt-2 text-sm text-red-700">
            {error ?? 'The requested trip could not be found.'}
          </p>
        </div>
      </div>
    )
  }

  const planningRequirements = trip.planningRequirements
  const requirementEntries = planningRequirements
    ? Object.entries(planningRequirements)
    : []

  return (
    <div className="mx-auto max-w-5xl space-y-8">
      {navigationState?.successMessage && trip.status === 'PLANNING' && (
        <div
          role="status"
          className="rounded-xl border border-green-200 bg-green-50 p-4 text-sm text-green-800"
        >
          {navigationState.successMessage}
        </div>
      )}

      {navigationState?.warningMessage && (
        <div
          role="alert"
          className="rounded-xl border border-amber-200 bg-amber-50 p-4 text-sm text-amber-800"
        >
          {navigationState.warningMessage}
        </div>
      )}

      <div>
        <Link
          to="/trips"
          className="text-sm font-semibold text-sky-700 hover:text-sky-900"
        >
          ← Back to My Trips
        </Link>
      </div>

      <section className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm sm:p-8">
        <p className="text-sm font-medium uppercase tracking-wide text-sky-600">
          TRIP OVERVIEW
        </p>

        <h1 className="mt-3 text-3xl font-bold tracking-tight text-slate-900">
          {trip.title}
        </h1>

        <p className="mt-2 text-lg text-slate-500">
          {trip.destination}
          {trip.country ? `, ${trip.country}` : ''}
        </p>

        <div className="mt-6 flex flex-wrap items-center justify-between gap-4">
          <div className="flex flex-wrap gap-3">
            <span className="rounded-full bg-slate-100 px-4 py-2 text-sm font-medium text-slate-700">
              {trip.status}
            </span>

            {trip.travelStyle && (
              <span className="rounded-full bg-sky-50 px-4 py-2 text-sm font-medium text-sky-700">
                {trip.travelStyle}
              </span>
            )}
          </div>

          <div className="flex flex-wrap gap-3">
            {canEdit && (
              <>
                <Link
                  to={`/trips/${trip.id}/edit`}
                  className="inline-flex items-center justify-center rounded-xl bg-slate-900 px-5 py-3 text-sm font-semibold text-white transition hover:bg-slate-700"
                >
                  Edit trip
                </Link>

                <button
                  type="button"
                  onClick={() =>
                    navigate('/destinations', {
                      state: { targetTripId: trip.id },
                    })
                  }
                  className="inline-flex items-center justify-center rounded-xl border border-sky-200 bg-sky-50 px-5 py-3 text-sm font-semibold text-sky-700 transition hover:bg-sky-100"
                >
                  + Add attractions
                </button>
              </>
            )}

            {role === 'OWNER' && (
              <button
                type="button"
                onClick={() => {
                  setDeleteError(null)
                  setIsDeleteDialogOpen(true)
                }}
                className="inline-flex items-center justify-center rounded-xl border border-red-200 bg-white px-5 py-3 text-sm font-semibold text-red-600 transition hover:border-red-300 hover:bg-red-50"
              >
                Delete trip
              </button>
            )}
          </div>
        </div>
      </section>

      <DisruptionPanel
        tripId={trip.id}
        onChange={() => setPlanVersion((version) => version + 1)}
      />

      <div
        role="tablist"
        aria-label="Trip sections"
        className="flex gap-1 overflow-x-auto rounded-xl border border-slate-200 bg-white p-1 shadow-sm"
      >
        {TABS.map((name) => (
          <button
            key={name}
            type="button"
            role="tab"
            aria-selected={tab === name}
            onClick={() => setTab(name)}
            className={`flex-1 rounded-lg px-4 py-2.5 text-sm font-semibold transition ${
              tab === name
                ? 'bg-slate-900 text-white'
                : 'text-slate-600 hover:bg-slate-100'
            }`}
          >
            {name}
          </button>
        ))}
      </div>

      {tab === 'Plan' && <ItineraryPanel key={planVersion} tripId={trip.id} />}
      {tab === 'Booking' && (
        <BookingPanel
          key={planVersion}
          tripId={trip.id}
          canEdit={canEdit}
          onStatusChange={refreshTrip}
        />
      )}
      {tab === 'Group' && <GroupPanel tripId={trip.id} />}
      {tab === 'Costs' && <ExpensesPanel tripId={trip.id} />}

      {tab === 'Details' && (
        <>
          <section className="grid gap-5 sm:grid-cols-2">
            <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
              <p className="text-sm font-medium text-slate-500">Travel dates</p>
              <p className="mt-3 text-lg font-semibold text-slate-900">
                {formatDate(trip.startDate)}
              </p>
              <p className="mt-1 text-sm text-slate-500">
                to {formatDate(trip.endDate)}
              </p>
            </div>

            <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
              <p className="text-sm font-medium text-slate-500">Travellers</p>
              <p className="mt-3 text-2xl font-semibold text-slate-900">
                {trip.travelerCount}
              </p>
              <p className="mt-1 text-sm text-slate-500">
                {trip.travelerCount === 1 ? 'Traveller' : 'Travellers'}
              </p>
            </div>

            <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
              <p className="text-sm font-medium text-slate-500">Estimated budget</p>
              <p className="mt-3 text-2xl font-semibold text-slate-900">
                {formatBudget(trip)}
              </p>
            </div>

            <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
              <p className="text-sm font-medium text-slate-500">Starting location</p>
              <p className="mt-3 text-lg font-semibold text-slate-900">
                {trip.origin || 'Not specified'}
              </p>
            </div>
          </section>

          <section className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm sm:p-8">
            <h2 className="text-lg font-semibold text-slate-900">
              Planning preferences
            </h2>

            <div className="mt-5 grid gap-5 sm:grid-cols-2">
              <div>
                <p className="text-sm text-slate-500">Travel style</p>
                <p className="mt-1 font-medium text-slate-900">
                  {trip.travelStyle || 'Not specified'}
                </p>
              </div>

              <div>
                <p className="text-sm text-slate-500">Currency</p>
                <p className="mt-1 font-medium text-slate-900">
                  {trip.currency || 'Not specified'}
                </p>
              </div>
            </div>

            {requirementEntries.length > 0 && (
              <div className="mt-6 border-t border-slate-100 pt-5">
                <h3 className="font-medium text-slate-900">
                  Additional requirements
                </h3>

                <dl className="mt-4 space-y-4">
                  {requirementEntries.map(([key, value]) => (
                    <div key={key}>
                      <dt className="text-sm font-medium capitalize text-slate-500">
                        {key.replace(/([A-Z])/g, ' $1').replace(/[_-]/g, ' ')}
                      </dt>
                      <dd className="mt-1 whitespace-pre-wrap text-sm text-slate-800">
                        {typeof value === 'string'
                          ? value
                          : JSON.stringify(value, null, 2)}
                      </dd>
                    </div>
                  ))}
                </dl>
              </div>
            )}

            {requirementEntries.length === 0 && (
              <p className="mt-5 text-sm text-slate-500">
                No additional planning requirements have been saved.
              </p>
            )}
          </section>

          <section className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm sm:p-8">
            <div className="flex flex-wrap items-center justify-between gap-3">
              <div>
                <h2 className="text-lg font-semibold text-slate-900">
                  Saved attractions
                </h2>

                <p className="mt-1 text-sm text-slate-500">
                  Places you have selected for this trip.
                </p>
              </div>

              <span className="rounded-full bg-sky-50 px-3 py-1.5 text-sm font-medium text-sky-700">
                {activities.length} {activities.length === 1 ? 'place' : 'places'}
              </span>
            </div>

            {activityActionError && (
              <p
                role="alert"
                className="mt-4 rounded-xl bg-red-50 p-3 text-sm text-red-700"
              >
                {activityActionError}
              </p>
            )}

            {isLoadingActivities && (
              <p className="mt-6 text-sm text-slate-500">
                Loading saved attractions...
              </p>
            )}

            {!isLoadingActivities && activitiesError && (
              <p
                role="alert"
                className="mt-6 rounded-xl bg-red-50 p-4 text-sm text-red-700"
              >
                {activitiesError}
              </p>
            )}

            {!isLoadingActivities && !activitiesError && activities.length === 0 && (
              <div className="mt-6 rounded-xl border border-dashed border-slate-300 p-6 text-center">
                <p className="font-medium text-slate-700">
                  No attractions added yet
                </p>
                <p className="mt-1 text-sm text-slate-500">
                  Explore destinations to find places you would like to visit.
                </p>
                <Link
                  to="/destinations"
                  className="mt-4 inline-flex rounded-xl bg-slate-900 px-4 py-2.5 text-sm font-semibold text-white hover:bg-slate-700"
                >
                  Explore destinations
                </Link>
              </div>
            )}

            {!isLoadingActivities && !activitiesError && activities.length > 0 && (
              <div className="mt-6 space-y-3">
                {activities.map((activity, index) => (
                  <article
                    key={activity.id}
                    className="rounded-xl border border-slate-200 p-4"
                  >
                    <div className="flex items-start gap-3">
                      <span className="flex h-8 w-8 shrink-0 items-center justify-center rounded-lg bg-sky-50 text-sm font-semibold text-sky-700">
                        {index + 1}
                      </span>

                      <div className="min-w-0 flex-1">
                        <h3 className="font-semibold text-slate-900">
                          {activity.name}
                        </h3>

                        {activity.formattedAddress && (
                          <p className="mt-1 text-sm text-slate-500">
                            {activity.formattedAddress}
                          </p>
                        )}

                        {activity.categories.length > 0 && (
                          <div className="mt-3 flex flex-wrap gap-2">
                            {activity.categories.map((category) => (
                              <span
                                key={category}
                                className="rounded-full bg-slate-100 px-2.5 py-1 text-xs text-slate-600"
                              >
                                {category}
                              </span>
                            ))}
                          </div>
                        )}
                      </div>

                      <button
                        type="button"
                        onClick={() => handleDeleteActivity(activity.id)}
                        disabled={deletingActivityId !== null}
                        className="shrink-0 rounded-lg px-3 py-2 text-sm font-medium text-red-600 transition hover:bg-red-50 disabled:cursor-not-allowed disabled:opacity-50"
                      >
                        {deletingActivityId === activity.id ? 'Removing...' : 'Remove'}
                      </button>
                    </div>
                  </article>
                ))}
              </div>
            )}
          </section>

          <section className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
            <h2 className="font-semibold text-slate-900">Record information</h2>
            <div className="mt-4 grid gap-4 text-sm sm:grid-cols-2">
              <div>
                <p className="text-slate-500">Trip ID</p>
                <p className="mt-1 font-medium text-slate-800">{trip.id}</p>
              </div>
              <div>
                <p className="text-slate-500">Created</p>
                <p className="mt-1 font-medium text-slate-800">
                  {fromUtc(trip.createdAt)}
                </p>
              </div>
              <div>
                <p className="text-slate-500">Last updated</p>
                <p className="mt-1 font-medium text-slate-800">
                  {fromUtc(trip.updatedAt)}
                </p>
              </div>
            </div>
          </section>

        </>
      )}

      <ConfirmDialog
        isOpen={isDeleteDialogOpen}
        title="Delete this trip?"
        description={`You are about to permanently delete "${trip.title}". This action cannot be undone. Tickets and rooms you booked on other websites stay booked.`}
        confirmLabel="Delete trip"
        busyLabel="Deleting..."
        isLoading={isDeleting}
        error={deleteError}
        onConfirm={handleDeleteTrip}
        onCancel={() => {
          if (!isDeleting) {
            setIsDeleteDialogOpen(false)
            setDeleteError(null)
          }
        }}
      />
    </div>
  )
}

export default TripDetailsPage
