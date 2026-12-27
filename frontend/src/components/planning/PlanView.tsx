import { useMemo, type ReactNode, type Ref } from 'react'

import { findDestination } from '../../lib/destinations'
import { dateRange, money, people } from '../../lib/format'
import type { TripDay } from '../../lib/tripDays'
import type { Comfort, PlanDay, TripPlan } from '../../types/planning'
import DestinationPhoto from '../destinations/DestinationPhoto'
import PriceCard from '../trip/PriceCard'
import TripDays from '../trip/TripDays'
import { Notice } from '../ui/basics'

const COST_LABELS: Record<string, string> = {
  TRANSPORT: 'Getting there and back',
  STAY: 'Hotel',
  LOCAL_TRAVEL: 'Local cabs',
  FOOD: 'Food',
  ACTIVITIES: 'Entry fees',
}

const COMFORT: Record<Comfort, string> = {
  BUDGET: 'low cost',
  STANDARD: 'standard comfort',
  PREMIUM: 'luxury',
}

function weatherText(weather: PlanDay['weather']): string | null {
  return (
    weather &&
    `${weather.summary}, ${weather.minCelsius} to ${weather.maxCelsius} °C, ${weather.rainChancePercent}% chance of rain`
  )
}

const toTripDay = (day: PlanDay): TripDay => ({
  number: day.number,
  date: day.date,
  title: day.title,
  weather: weatherText(day.weather),
  stops: day.items.map((item) => ({ ...item, key: `${item.start}-${item.title}` })),
})

interface PlanViewProps {
  plan: TripPlan
  titleRef: Ref<HTMLHeadingElement>
  /** Opens the form */
  changeButton: ReactNode
  /** Saves the plan or opens the saved trip */
  action: ReactNode
  /** What the action means, in a sentence */
  actionNote?: string
}

function PlanView({ plan, titleRef, changeButton, action, actionNote }: PlanViewProps) {
  const destination = findDestination(plan.destination.name)
  const { startDate, endDate, travelers, budget } = plan.request
  const days = useMemo(() => plan.days.map(toTripDay), [plan])

  return (
    <div className="space-y-5">
      <header className="overflow-hidden rounded-2xl border border-slate-200 bg-white">
        {destination && (
          <DestinationPhoto
            destination={destination}
            sizes="(min-width: 1152px) 1104px, 100vw"
            hasDescription
            className="h-44 w-full sm:h-64"
          />
        )}
        <div className="flex flex-wrap items-center justify-between gap-4 p-5 sm:p-6">
          <div>
            <h2
              ref={titleRef}
              tabIndex={-1}
              className="text-2xl font-bold tracking-tight text-slate-900 outline-none sm:text-3xl"
            >
              {plan.title}
            </h2>
            <p className="mt-1 text-lg text-slate-600">
              {dateRange(startDate, endDate)}, {people(travelers)}, {COMFORT[plan.comfort]}
            </p>
          </div>
          {changeButton}
        </div>
      </header>

      {plan.warnings.length > 0 && (
        <Notice tone="warning">
          <ul className="space-y-1">
            {plan.warnings.map((warning) => (
              <li key={warning}>{warning}</li>
            ))}
          </ul>
        </Notice>
      )}

      <TripDays
        town={plan.destination.name}
        days={days}
        total={plan.total}
        action={action}
        price={
          <PriceCard
            total={plan.total}
            travelers={travelers}
            budget={budget}
            costs={Object.entries(plan.costs).map(([category, amount = 0]) => [
              COST_LABELS[category] ?? category,
              amount,
            ])}
            action={
              <>
                {action}
                {actionNote && <p className="text-sm text-slate-600">{actionNote}</p>}
              </>
            }
          >
            {plan.alternatives.length > 0 && (
              <p className="mt-5 text-sm text-slate-600">
                The same trip in another class:{' '}
                {plan.alternatives
                  .map((other) => `${COMFORT[other.comfort]} ${money(other.total)}`)
                  .join(', ')}
              </p>
            )}
          </PriceCard>
        }
      />

      <p className="text-sm text-slate-600">
        All times and prices are estimates, not live offers. You see the real ones on the website
        where you book.
      </p>
    </div>
  )
}

export default PlanView
