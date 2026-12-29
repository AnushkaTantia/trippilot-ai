import type { PriceRange, TrainRide, TripPlan } from '../types/planning'
import { duration, money } from './format'

/** "usually ₹1,900 to ₹2,500" */
export const usually = ({ low, high }: PriceRange) => `usually ${money(low)} to ${money(high)}`

const MONTH = new Intl.DateTimeFormat('en-IN', { month: 'long', year: 'numeric' })

/** "December 2026": how old the prices in a plan are. Plans from before we knew it have none. */
export function pricesFrom(plan: TripPlan): string | null {
  const month = plan.days
    .flatMap(({ items }) => items)
    .map(({ offer }) => offer?.details.pricesAsOf)
    .find(Boolean)
  return month ? MONTH.format(new Date(`${month}-01T00:00:00`)) : null
}

/** Indian Railways has no page that opens with a train filled in, but this one has. */
export const timetableUrl = ({ number }: TrainRide) =>
  `https://www.railyatri.in/time-table/${encodeURIComponent(number)}`

/** What to do between two trains */
export function changeText(first: TrainRide, second: TrainRide): string {
  const minutes = (Date.parse(second.departure) - Date.parse(first.arrival)) / 60_000
  return first.to === second.from
    ? `Change at ${first.to}, ${duration(minutes)} to wait`
    : `Go from ${first.to} to ${second.from}, ${duration(minutes)} until the next train`
}
