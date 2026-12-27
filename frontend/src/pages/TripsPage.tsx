import { Luggage, Route, Search } from 'lucide-react'
import { useCallback, useState } from 'react'
import { Link } from 'react-router-dom'

import TripCard from '../components/trips/TripCard'
import { chipClass, chosenChipClass, EmptyState, inputClass, Loading, Page, primaryButton, Problem, secondaryButton } from '../components/ui/basics'
import { useAuth } from '../context/AuthContext'
import { useLoad } from '../hooks/useLoad'
import { phaseOf, type TripPhase } from '../lib/trips'
import { getMyTrips } from '../services/tripService'

const FILTERS: [TripPhase | 'all', string][] = [
  ['all', 'All'],
  ['upcoming', 'Coming up'],
  ['ongoing', 'Happening now'],
  ['finished', 'Finished'],
]

/** With only a few trips, a search box is in the way. */
const MANY_TRIPS = 4

function TripsPage() {
  const token = useAuth().token ?? ''
  const load = useCallback(() => getMyTrips(token), [token])
  const { data, error, reload } = useLoad(load)
  const [search, setSearch] = useState('')
  const [filter, setFilter] = useState<TripPhase | 'all'>('all')

  const query = search.trim().toLowerCase()
  const shown = (data ?? [])
    .filter(
      (trip) =>
        (filter === 'all' || phaseOf(trip) === filter) &&
        [trip.title, trip.destination, trip.country].some((text) =>
          text?.toLowerCase().includes(query),
        ),
    )
    // Trips that are over go to the end, the latest first.
    .sort((a, b) => {
      const isOver = [a, b].map((trip) => phaseOf(trip) === 'finished')
      if (isOver[0] !== isOver[1]) return isOver[0] ? 1 : -1
      const order = a.startDate.localeCompare(b.startDate)
      return isOver[0] ? -order : order
    })

  return (
    <Page
      title="My trips"
      actions={
        data &&
        data.length > 0 && (
          <>
            <Link to="/trips/new" className={secondaryButton}>
              Add one by hand
            </Link>
            <Link to="/plan" className={primaryButton}>
              <Route aria-hidden className="size-5" />
              Plan a trip
            </Link>
          </>
        )
      }
    >
      <div className="space-y-6">
        <Problem text={error} onRetry={reload} />
        {!data && !error && <Loading cards={3} columns />}

        {data?.length === 0 && (
          <EmptyState
            icon={Luggage}
            title="No trips yet"
            text="Every trip you plan or join is kept here, with its bookings and costs."
          >
            <Link to="/plan" className={primaryButton}>
              Plan a trip
            </Link>
            <Link to="/trips/new" className={secondaryButton}>
              Add one by hand
            </Link>
          </EmptyState>
        )}

        {data && data.length >= MANY_TRIPS && (
          <div className="flex flex-col gap-4 lg:flex-row lg:items-center lg:justify-between">
            <div className="flex flex-wrap gap-2">
              {FILTERS.map(([value, name]) => (
                <button
                  key={value}
                  type="button"
                  aria-pressed={filter === value}
                  onClick={() => setFilter(value)}
                  className={filter === value ? chosenChipClass : chipClass}
                >
                  {name}
                </button>
              ))}
            </div>
            <div className="relative lg:w-80">
              <Search
                aria-hidden
                className="pointer-events-none absolute left-3.5 top-1/2 size-5 -translate-y-1/2 text-slate-500"
              />
              <input
                type="search"
                aria-label="Search your trips"
                placeholder="Search your trips"
                value={search}
                onChange={(event) => setSearch(event.target.value)}
                className={`${inputClass} pl-11`}
              />
            </div>
          </div>
        )}

        {data && data.length > 0 && shown.length === 0 && (
          <EmptyState icon={Search} title="Nothing found" text="No trip matches your search.">
            <button
              type="button"
              className={secondaryButton}
              onClick={() => {
                setSearch('')
                setFilter('all')
              }}
            >
              Show all trips
            </button>
          </EmptyState>
        )}

        <div className="grid gap-5 sm:grid-cols-2 lg:grid-cols-3">
          {shown.map((trip) => (
            <TripCard key={trip.id} trip={trip} />
          ))}
        </div>
      </div>
    </Page>
  )
}

export default TripsPage
