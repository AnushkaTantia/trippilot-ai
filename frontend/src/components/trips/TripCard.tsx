import { CalendarDays, IndianRupee, Users } from 'lucide-react'
import { Link } from 'react-router-dom'

import { dateRange, money, people } from '../../lib/format'
import { phaseOf, statusOf } from '../../lib/trips'
import type { Trip } from '../../types/trip'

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
  return (
    <article className="relative flex flex-col rounded-2xl border border-slate-200 bg-white p-5 transition hover:border-brand-600 hover:shadow-md sm:p-6">
      <div>
        <TripBadge trip={trip} />
      </div>
      <h2 className="mt-4 text-xl font-semibold text-slate-900">
        {/* The link covers the whole card. */}
        <Link to={`/trips/${trip.id}`} className="after:absolute after:inset-0 after:rounded-2xl">
          {trip.title}
        </Link>
      </h2>
      <p className="mt-0.5 text-slate-600">{trip.destination}</p>
      <div className="mt-5 text-sm text-slate-700">
        <TripFacts trip={trip} />
      </div>
    </article>
  )
}

export default TripCard
