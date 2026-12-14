import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'

import { useAuth } from '../context/AuthContext'
import { getMyTrips } from '../services/tripService'
import type { Trip } from '../types/trip'

function DashboardPage() {
  const { user, token } = useAuth()

  const [trips, setTrips] = useState<Trip[]>([])
  const [isLoading, setIsLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)

  useEffect(() => {
    let cancelled = false

    async function loadTrips() {
      if (!token) {
        setIsLoading(false)
        return
      }

      try {
        setIsLoading(true)
        setError(null)

        const data = await getMyTrips(token)

        if (!cancelled) {
          setTrips(data)
        }
      } catch (err) {
        if (!cancelled) {
          setError(
            err instanceof Error
              ? err.message
              : 'Unable to load your trips.',
          )
        }
      } finally {
        if (!cancelled) {
          setIsLoading(false)
        }
      }
    }

    loadTrips()

    return () => {
      cancelled = true
    }
  }, [token])

  const today = new Date()
  const todayKey = [
    today.getFullYear(),
    String(today.getMonth() + 1).padStart(2, '0'),
    String(today.getDate()).padStart(2, '0'),
  ].join('-')

  const upcomingTrips = trips
    .filter((trip) => trip.endDate >= todayKey)
    .sort((a, b) => a.startDate.localeCompare(b.startDate))

  const pastTrips = trips.filter((trip) => trip.endDate < todayKey)

  const inProgressTrips = trips.filter(
    (trip) => trip.startDate <= todayKey && trip.endDate >= todayKey,
  )

  const recentTrips = [...trips]
    .sort((a, b) => b.createdAt.localeCompare(a.createdAt))
    .slice(0, 3)

  const firstName = user?.firstName || 'traveller'

  return (
    <div className="mx-auto max-w-7xl space-y-8">
      <section>
        <p className="text-sm font-medium text-sky-600">
          YOUR TRAVEL WORKSPACE
        </p>

        <div className="mt-2 flex flex-col justify-between gap-4 sm:flex-row sm:items-end">
          <div>
            <h1 className="text-3xl font-bold tracking-tight text-slate-900">
              Welcome back, {firstName}!
            </h1>
            <p className="mt-2 text-slate-500">
              Your next adventure starts with a plan.
            </p>
          </div>

          <Link
            to="/trips"
            className="inline-flex items-center justify-center rounded-xl bg-slate-900 px-5 py-3 text-sm font-semibold text-white transition hover:bg-slate-700"
          >
            + Plan a trip
          </Link>
        </div>
      </section>

      {error && (
        <div
          role="alert"
          className="rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-700"
        >
          <p>{error}</p>
          <button
            onClick={() => window.location.reload()}
            className="mt-2 font-semibold underline"
          >
            Reload dashboard
          </button>
        </div>
      )}

      <section className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
        {[
          { label: 'Total trips', value: trips.length },
          { label: 'Upcoming trips', value: upcomingTrips.length },
          { label: 'In progress', value: inProgressTrips.length },
          { label: 'Completed trips', value: pastTrips.length },
        ].map((stat) => (
          <div
            key={stat.label}
            className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm"
          >
            <p className="text-sm font-medium text-slate-500">
              {stat.label}
            </p>
            <p className="mt-3 text-3xl font-bold text-slate-900">
              {isLoading ? '—' : stat.value}
            </p>
          </div>
        ))}
      </section>

      <section className="grid gap-6 xl:grid-cols-3">
        <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm xl:col-span-2">
          <div className="flex items-center justify-between gap-4">
            <div>
              <h2 className="text-lg font-semibold text-slate-900">
                Upcoming adventures
              </h2>
              <p className="mt-1 text-sm text-slate-500">
                Your next planned journeys
              </p>
            </div>

            <Link
              to="/trips"
              className="text-sm font-semibold text-sky-700 hover:text-sky-900"
            >
              View all
            </Link>
          </div>

          {isLoading ? (
            <p className="py-12 text-center text-sm text-slate-500">
              Loading your trips...
            </p>
          ) : upcomingTrips.length === 0 ? (
            <div className="py-12 text-center">
              <p className="font-medium text-slate-800">
                No upcoming trips yet
              </p>
              <p className="mt-2 text-sm text-slate-500">
                Start planning your next adventure.
              </p>
              <Link
                to="/trips"
                className="mt-4 inline-block text-sm font-semibold text-sky-700 hover:text-sky-900"
              >
                Explore your trips →
              </Link>
            </div>
          ) : (
            <div className="mt-6 divide-y divide-slate-100">
              {upcomingTrips.slice(0, 3).map((trip) => (
                <Link
                  key={trip.id}
                  to={`/trips/${trip.id}`}
                  className="flex flex-col justify-between gap-2 py-4 transition hover:bg-slate-50 sm:flex-row sm:items-center"
                >
                  <div>
                    <p className="font-semibold text-slate-900">
                      {trip.title}
                    </p>
                    <p className="mt-1 text-sm text-slate-500">
                      {trip.destination}
                      {trip.country ? `, ${trip.country}` : ''}
                    </p>
                  </div>

                  <div className="text-sm text-slate-500 sm:text-right">
                    <p>{trip.startDate} – {trip.endDate}</p>
                    <p className="mt-1">
                      {trip.travelerCount} traveller(s)
                    </p>
                  </div>
                </Link>
              ))}
            </div>
          )}
        </div>

        <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
          <h2 className="text-lg font-semibold text-slate-900">
            Recently added
          </h2>
          <p className="mt-1 text-sm text-slate-500">
            Your latest trip plans
          </p>

          {isLoading ? (
            <p className="py-10 text-center text-sm text-slate-500">
              Loading...
            </p>
          ) : recentTrips.length === 0 ? (
            <p className="py-10 text-center text-sm text-slate-500">
              Your saved trips will appear here.
            </p>
          ) : (
            <div className="mt-5 space-y-4">
              {recentTrips.map((trip) => (
                <Link
                  key={trip.id}
                  to={`/trips/${trip.id}`}
                  className="block rounded-xl border border-slate-100 p-3 transition hover:border-sky-200 hover:bg-sky-50/40"
                >
                  <p className="font-medium text-slate-900">
                    {trip.title}
                  </p>
                  <p className="mt-1 text-sm text-slate-500">
                    {trip.destination}
                  </p>
                </Link>
              ))}
            </div>
          )}
        </div>
      </section>
    </div>
  )
}

export default DashboardPage