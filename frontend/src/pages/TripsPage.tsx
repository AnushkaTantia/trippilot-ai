
import { useCallback, useEffect, useMemo, useState } from 'react'
import { Link } from 'react-router-dom'

import { useAuth } from '../context/AuthContext'
import { getMyTrips } from '../services/tripService'
import type { Trip } from '../types/trip'

type TripFilter = 'all' | 'upcoming' | 'ongoing' | 'completed'

function getTodayKey() {
  const today = new Date()

  return [
    today.getFullYear(),
    String(today.getMonth() + 1).padStart(2, '0'),
    String(today.getDate()).padStart(2, '0'),
  ].join('-')
}

function getTripCategory(trip: Trip): Exclude<TripFilter, 'all'> {
  const today = getTodayKey()

  if (trip.endDate < today) return 'completed'
  if (trip.startDate <= today && trip.endDate >= today) return 'ongoing'

  return 'upcoming'
}

function formatDate(date: string) {
  const [year, month, day] = date.split('-').map(Number)

  return new Intl.DateTimeFormat('en-IN', {
    day: 'numeric',
    month: 'short',
    year: 'numeric',
  }).format(new Date(year, month - 1, day))
}

function formatBudget(trip: Trip) {
  if (trip.estimatedBudget == null) return 'Budget not set'

  return new Intl.NumberFormat('en-IN', {
    style: 'currency',
    currency: trip.currency || 'INR',
    maximumFractionDigits: 0,
  }).format(trip.estimatedBudget)
}

function TripsPage() {
  const { token } = useAuth()

  const [trips, setTrips] = useState<Trip[]>([])
  const [isLoading, setIsLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)
  const [search, setSearch] = useState('')
  const [activeFilter, setActiveFilter] = useState<TripFilter>('all')

  const loadTrips = useCallback(async () => {
    if (!token) {
      setError('Your session is unavailable. Please sign in again.')
      setIsLoading(false)
      return
    }

    try {
      setIsLoading(true)
      setError(null)

      const data = await getMyTrips(token)
      setTrips(data)
    } catch (err) {
      setError(
        err instanceof Error ? err.message : 'Unable to load your trips.',
      )
    } finally {
      setIsLoading(false)
    }
  }, [token])

  useEffect(() => {
    void loadTrips()
  }, [loadTrips])

  const filteredTrips = useMemo(() => {
    const query = search.trim().toLowerCase()

    return trips
      .filter((trip) => {
        const matchesSearch =
          !query ||
          trip.title.toLowerCase().includes(query) ||
          trip.destination.toLowerCase().includes(query) ||
          (trip.country ?? '').toLowerCase().includes(query)

        const matchesFilter =
          activeFilter === 'all' ||
          getTripCategory(trip) === activeFilter

        return matchesSearch && matchesFilter
      })
      .sort((a, b) => a.startDate.localeCompare(b.startDate))
  }, [trips, search, activeFilter])

  const filterOptions: { label: string; value: TripFilter }[] = [
    { label: 'All trips', value: 'all' },
    { label: 'Upcoming', value: 'upcoming' },
    { label: 'Ongoing', value: 'ongoing' },
    { label: 'Completed', value: 'completed' },
  ]

  return (
    <div className="mx-auto max-w-7xl space-y-8">
      <section className="flex flex-col justify-between gap-4 sm:flex-row sm:items-end">
        <div>
          <p className="text-sm font-medium text-sky-600">
            YOUR JOURNEYS
          </p>
          <h1 className="mt-2 text-3xl font-bold tracking-tight text-slate-900">
            My Trips
          </h1>
          <p className="mt-2 text-slate-500">
            Manage your travel plans, explore your upcoming journeys, and
            revisit past adventures.
          </p>
        </div>

        <div className="flex items-center gap-3">
          <button
            type="button"
            onClick={() => void loadTrips()}
            disabled={isLoading}
            className="rounded-xl border border-slate-200 bg-white px-4 py-3 text-sm font-semibold text-slate-700 transition hover:bg-slate-50 disabled:opacity-50"
          >
            Refresh
          </button>

          <Link
            to="/trips/new"
            className="rounded-xl bg-slate-900 px-5 py-3 text-sm font-semibold text-white transition hover:bg-slate-700"
          >
            + Create Trip
          </Link>
        </div>
      </section>

      <section className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
        {[
          { label: 'Total trips', value: trips.length },
          {
            label: 'Upcoming',
            value: trips.filter((trip) => getTripCategory(trip) === 'upcoming').length,
          },
          {
            label: 'Ongoing',
            value: trips.filter((trip) => getTripCategory(trip) === 'ongoing').length,
          },
          {
            label: 'Completed',
            value: trips.filter((trip) => getTripCategory(trip) === 'completed').length,
          },
        ].map((stat) => (
          <div
            key={stat.label}
            className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm"
          >
            <p className="text-sm font-medium text-slate-500">{stat.label}</p>
            <p className="mt-2 text-2xl font-bold text-slate-900">
              {isLoading ? '—' : stat.value}
            </p>
          </div>
        ))}
      </section>

      <section className="space-y-5">
        <div className="flex flex-col gap-4 lg:flex-row lg:items-center lg:justify-between">
          <div className="flex flex-wrap gap-2">
            {filterOptions.map((filter) => (
              <button
                key={filter.value}
                type="button"
                onClick={() => setActiveFilter(filter.value)}
                aria-pressed={activeFilter === filter.value}
                className={`rounded-full px-4 py-2 text-sm font-medium transition ${
                  activeFilter === filter.value
                    ? 'bg-slate-900 text-white'
                    : 'border border-slate-200 bg-white text-slate-600 hover:bg-slate-50'
                }`}
              >
                {filter.label}
              </button>
            ))}
          </div>

          <div className="w-full lg:max-w-sm">
            <label htmlFor="trip-search" className="sr-only">
              Search trips
            </label>
            <input
              id="trip-search"
              type="search"
              value={search}
              onChange={(event) => setSearch(event.target.value)}
              placeholder="Search by trip or destination..."
              className="w-full rounded-xl border border-slate-200 bg-white px-4 py-3 text-sm text-slate-900 outline-none transition placeholder:text-slate-400 focus:border-sky-500 focus:ring-2 focus:ring-sky-100"
            />
          </div>
        </div>

        {error && (
          <div
            role="alert"
            className="rounded-xl border border-red-200 bg-red-50 p-5 text-sm text-red-700"
          >
            <p>{error}</p>
            <button
              type="button"
              onClick={() => void loadTrips()}
              className="mt-2 font-semibold underline"
            >
              Try again
            </button>
          </div>
        )}

        {isLoading ? (
          <div className="rounded-2xl border border-slate-200 bg-white py-20 text-center">
            <p className="text-sm text-slate-500">Loading your trips...</p>
          </div>
        ) : !error && trips.length === 0 ? (
          <div className="rounded-2xl border border-dashed border-slate-300 bg-white px-6 py-20 text-center">
            <div className="mx-auto flex h-14 w-14 items-center justify-center rounded-2xl bg-sky-50 text-2xl">
              ✈
            </div>
            <h2 className="mt-5 text-lg font-semibold text-slate-900">
              Your journeys start here
            </h2>
            <p className="mx-auto mt-2 max-w-md text-sm leading-6 text-slate-500">
              You haven't created any trips yet. Your saved travel plans will
              appear here once you start planning.
            </p>
          </div>
        ) : !error && filteredTrips.length === 0 ? (
          <div className="rounded-2xl border border-slate-200 bg-white px-6 py-16 text-center">
            <h2 className="font-semibold text-slate-900">
              No matching trips found
            </h2>
            <p className="mt-2 text-sm text-slate-500">
              Try changing your search or selecting another filter.
            </p>
            <button
              type="button"
              onClick={() => {
                setSearch('')
                setActiveFilter('all')
              }}
              className="mt-4 text-sm font-semibold text-sky-700 hover:text-sky-900"
            >
              Clear filters
            </button>
          </div>
        ) : !error ? (
          <div className="grid gap-5 md:grid-cols-2 xl:grid-cols-3">
            {filteredTrips.map((trip) => {
              const category = getTripCategory(trip)

              const statusStyles = {
                upcoming: 'bg-sky-50 text-sky-700',
                ongoing: 'bg-emerald-50 text-emerald-700',
                completed: 'bg-slate-100 text-slate-600',
              }

              return (
                <article
                  key={trip.id}
                  className="flex flex-col rounded-2xl border border-slate-200 bg-white p-6 shadow-sm transition hover:-translate-y-0.5 hover:shadow-md"
                >
                  <div className="flex items-start justify-between gap-3">
                    <span className="rounded-full bg-slate-100 px-3 py-1 text-xs font-medium text-slate-600">
                      {trip.status}
                    </span>
                    <span
                      className={`rounded-full px-3 py-1 text-xs font-semibold capitalize ${statusStyles[category]}`}
                    >
                      {category}
                    </span>
                  </div>

                  <div className="mt-5">
                    <h2 className="text-xl font-semibold text-slate-900">
                      {trip.title}
                    </h2>
                    <p className="mt-1 text-sm text-slate-500">
                      {trip.destination}
                      {trip.country ? `, ${trip.country}` : ''}
                    </p>
                  </div>

                  <div className="mt-6 space-y-3 border-t border-slate-100 pt-5">
                    <div className="flex justify-between gap-3 text-sm">
                      <span className="text-slate-500">Travel dates</span>
                      <span className="text-right font-medium text-slate-800">
                        {formatDate(trip.startDate)} – {formatDate(trip.endDate)}
                      </span>
                    </div>
                    <div className="flex justify-between gap-3 text-sm">
                      <span className="text-slate-500">Travellers</span>
                      <span className="font-medium text-slate-800">
                        {trip.travelerCount}
                      </span>
                    </div>
                    <div className="flex justify-between gap-3 text-sm">
                      <span className="text-slate-500">Estimated budget</span>
                      <span className="font-medium text-slate-800">
                        {formatBudget(trip)}
                      </span>
                    </div>
                  </div>

                  <div className="mt-6 border-t border-slate-100 pt-4">
                    <Link
                      to={`/trips/${trip.id}`}
                      className="inline-flex w-full items-center justify-center rounded-xl border border-slate-200 px-4 py-3 text-sm font-semibold text-slate-700 transition hover:border-sky-300 hover:bg-sky-50 hover:text-sky-800"
                    >
                      View trip details →
                    </Link>
                  </div>
                </article>
              )
            })}
          </div>
        ) : null}
      </section>
    </div>
  )
}

export default TripsPage
