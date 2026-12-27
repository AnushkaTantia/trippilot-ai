import { Compass, Route } from 'lucide-react'
import { useCallback } from 'react'
import { Link } from 'react-router-dom'

import Ideas from '../components/destinations/Ideas'
import PhotoBackdrop from '../components/destinations/PhotoBackdrop'
import TripCard, { TripBadge, TripFacts } from '../components/trips/TripCard'
import { accentButton, EmptyState, Loading, Page, primaryButton, Problem, secondaryButton, textButton } from '../components/ui/basics'
import GuestPlanOffer from '../components/planning/GuestPlanOffer'
import { useAuth } from '../context/AuthContext'
import { useLoad } from '../hooks/useLoad'
import { findDestination } from '../lib/destinations'
import { phaseOf } from '../lib/trips'
import { getMyTrips } from '../services/tripService'
import type { Trip } from '../types/trip'

function NextTrip({ trip }: { trip: Trip }) {
  const destination = findDestination(trip.destination)

  return (
    <section className="relative overflow-hidden rounded-3xl bg-brand-900 p-6 text-white sm:p-9">
      {destination && <PhotoBackdrop destination={destination} />}
      <div className="relative">
        <div className="flex flex-wrap items-center gap-3">
          <h2 className="text-lg font-medium text-brand-100">
            {phaseOf(trip) === 'ongoing' ? 'Your trip now' : 'Your next trip'}
          </h2>
          <TripBadge trip={trip} />
        </div>
        <p className="mt-3 text-3xl font-bold tracking-tight sm:text-4xl">{trip.title}</p>
        <div className="mt-4 text-lg text-brand-100">
          <TripFacts trip={trip} />
        </div>
        <div className="mt-7 flex flex-wrap gap-3">
          <Link to={`/trips/${trip.id}`} className={accentButton}>
            Open the trip
          </Link>
          <Link
            to={`/trips/${trip.id}?tab=booking`}
            className="inline-flex min-h-11 items-center rounded-xl border border-brand-400 px-5 py-2 text-base font-semibold hover:bg-white/10"
          >
            See what to book
          </Link>
        </div>
      </div>
    </section>
  )
}

function DashboardPage() {
  const { user, token } = useAuth()
  const load = useCallback(() => getMyTrips(token ?? ''), [token])
  const { data, error, reload } = useLoad(load)

  const ahead = (data ?? [])
    .filter((trip) => phaseOf(trip) !== 'finished' && trip.status !== 'CANCELLED')
    .sort((a, b) => a.startDate.localeCompare(b.startDate))
  const [next, ...later] = ahead

  return (
    <Page
      title={`Hello ${user?.firstName ?? ''}`.trim()}
      text="Where do you want to go?"
      actions={
        next && (
          <Link to="/plan" className={primaryButton}>
            <Route aria-hidden className="size-5" />
            Plan a trip
          </Link>
        )
      }
    >
      <div className="space-y-10">
        <GuestPlanOffer />
        <Problem text={error} onRetry={reload} />
        {!data && !error && <Loading cards={2} />}

        {data && !next && (
          <EmptyState
            icon={Route}
            title={data.length === 0 ? 'Plan your first trip' : 'No trip ahead'}
            text="Tell us where you start, where you want to go and when. You get a full plan with times and costs."
          >
            <Link to="/plan" className={primaryButton}>
              Plan a trip
            </Link>
            <Link to="/destinations" className={secondaryButton}>
              <Compass aria-hidden className="size-5" />
              Explore places
            </Link>
          </EmptyState>
        )}

        {next && <NextTrip trip={next} />}

        {later.length > 0 && (
          <section>
            <div className="mb-4 flex items-baseline justify-between gap-4">
              <h2 className="text-2xl font-semibold">After that</h2>
              <Link to="/trips" className={textButton}>
                All my trips
              </Link>
            </div>
            <div className="grid gap-5 sm:grid-cols-2 lg:grid-cols-3">
              {later.slice(0, 3).map((trip) => (
                <TripCard key={trip.id} trip={trip} />
              ))}
            </div>
          </section>
        )}

        {data && (
          <Ideas title="Ideas for a trip" text="Choose a month or what you enjoy. Tap a place to plan a trip there." />
        )}
      </div>
    </Page>
  )
}

export default DashboardPage
