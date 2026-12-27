import type { Trip } from '../types/trip'

export type TripPhase = 'upcoming' | 'ongoing' | 'finished'

/** Today as "2027-02-10", in the user's own time zone. */
export function today(): string {
  return new Date().toLocaleDateString('en-CA')
}

export function phaseOf(trip: Trip): TripPhase {
  const now = today()
  if (trip.endDate < now) return 'finished'
  return trip.startDate <= now ? 'ongoing' : 'upcoming'
}

const DAY_MS = 24 * 60 * 60 * 1000

/** A few words that say where a trip stands. */
export function statusOf(trip: Trip): string {
  if (trip.status === 'CANCELLED') return 'Cancelled'
  const phase = phaseOf(trip)
  if (phase === 'finished') return 'Finished'
  if (phase === 'ongoing') return 'Happening now'
  const days = Math.round((Date.parse(trip.startDate) - Date.parse(today())) / DAY_MS)
  return days === 1 ? 'Tomorrow' : `In ${days} days`
}
