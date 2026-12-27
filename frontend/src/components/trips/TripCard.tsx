import { CalendarDays, IndianRupee, MapPin, Users } from 'lucide-react'
import { Link } from 'react-router-dom'

import { findDestination } from '../../lib/destinations'
import { dateRange, money, people } from '../../lib/format'
import { phaseOf, statusOf } from '../../lib/trips'
import type { Trip } from '../../types/trip'
import DestinationPhoto from '../destinations/DestinationPhoto'

const COLORS = {
  upcoming: 'bg-brand-50 text-brand-800',
  ongoing: 'bg-emerald-100 text-emerald-900',
  finished: 'bg-slate-100 text-slate-700',
}

export function TripBadge({ trip }: { trip: Trip }) {
  const colors = trip.status === 'CANCELLED' ? 'bg-red-50 text-red-800' : COLORS[phaseOf(trip)]
  return (
    <span className={`inline-block rounded-full px-3 py-1 text-sm font-semibold ${colors}`}>
      {statusOf(trip)}
    </span>
  )
}

/** Dates, people and budget in one line of small icons. */
export function TripFacts({ trip }: { trip: Trip }) {
  const facts = [
    [CalendarDays, dateRange(trip.startDate, trip.endDate)],
    [Users, people(trip.travelerCount)],
    ...(trip.estimatedBudget
      ? [[IndianRupee, `Budget ${money(trip.estimatedBudget, trip.currency)}`] as const]
      : []),
  ] as const

  return (
    <ul className="flex flex-wrap gap-x-5 gap-y-1.5">
      {facts.map(([Icon, text]) => (
        <li key={text} className="flex items-center gap-1.5">
          <Icon aria-hidden className="size-4.5 shrink-0 opacity-70" strokeWidth={1.75} />
          {text}
        </li>
      ))}
    </ul>
  )
}

function TripCard({ trip }: { trip: Trip }) {
  const destination = findDestination(trip.destination)

  return (
    <article className="relative flex flex-col overflow-hidden rounded-2xl border border-slate-200 bg-white transition hover:border-brand-600 hover:shadow-md">
      {destination ? (
        <DestinationPhoto
          destination={destination}
          sizes="(min-width: 1024px) 360px, (min-width: 640px) 50vw, 100vw"
          className="h-40 w-full"
        />
      ) : (
        <div className="flex h-40 items-center justify-center bg-brand-100 text-brand-700">
          <MapPin aria-hidden className="size-10" strokeWidth={1.5} />
        </div>
      )}
      <div className="absolute left-4 top-4">
        <TripBadge trip={trip} />
      </div>
      <div className="p-5 sm:p-6">
        <h2 className="text-xl font-semibold text-slate-900">
          {/* The link covers the whole card. */}
          <Link to={`/trips/${trip.id}`} className="after:absolute after:inset-0 after:rounded-2xl">
            {trip.title}
          </Link>
        </h2>
        <p className="mt-0.5 text-slate-600">{trip.destination}</p>
        <div className="mt-5 text-sm text-slate-700">
          <TripFacts trip={trip} />
        </div>
      </div>
    </article>
  )
}

export default TripCard
