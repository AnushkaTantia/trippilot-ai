import { useMemo } from 'react'

import { findDestination } from '../../lib/destinations'
import { dateRange, money, people } from '../../lib/format'
import type { Comfort, TripPlan } from '../../types/planning'
import DestinationPhoto from '../destinations/DestinationPhoto'
import DayCard from '../trip/DayCard'
import TripMap from '../trip/TripMap'
import { Card, Notice } from '../ui/basics'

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

function PlanView({ plan }: { plan: TripPlan }) {
  const destination = findDestination(plan.destination.name)
  const budget = plan.request.budget
  const left = budget == null ? null : budget - plan.total

  const points = useMemo(
    () =>
      plan.days
        .flatMap((day) => day.items)
        .filter((item) => item.type === 'VISIT' || item.type === 'STAY')
        .flatMap((item) =>
          item.place
            ? [{ ...item.place, name: item.place.name, type: item.type }]
            : [],
        ),
    [plan],
  )

  return (
    <div className="space-y-5">
      <Card>
        {destination && (
          <DestinationPhoto
            destination={destination}
            sizes="(min-width: 1024px) 640px, 100vw"
            hasDescription
            className="-mx-5 -mt-5 mb-5 h-48 w-[calc(100%+2.5rem)] max-w-none rounded-t-2xl sm:-mx-6 sm:-mt-6 sm:h-60 sm:w-[calc(100%+3rem)]"
          />
        )}
        <div className="flex flex-wrap items-start justify-between gap-4">
          <div>
            <h2 className="text-2xl font-bold tracking-tight text-slate-900">{plan.title}</h2>
            <p className="mt-1 text-slate-600">
              {dateRange(plan.request.startDate, plan.request.endDate)},{' '}
              {people(plan.request.travelers)}, {COMFORT[plan.comfort]}
            </p>
          </div>
          <div className="sm:text-right">
            <p className="text-sm text-slate-600">Estimated cost</p>
            <p className="text-3xl font-bold text-slate-900">{money(plan.total)}</p>
            {left != null && (
              <p
                className={`text-sm font-medium ${left < 0 ? 'text-red-600' : 'text-emerald-700'}`}
              >
                {left < 0
                  ? `${money(-left)} over budget`
                  : `${money(left)} under budget`}
              </p>
            )}
          </div>
        </div>

        <dl className="mt-5 space-y-2.5">
          {Object.entries(plan.costs).map(([category, amount = 0]) => (
            <div
              key={category}
              className="grid grid-cols-[1fr_auto] items-center gap-x-3 gap-y-1"
            >
              <dt className="text-slate-600">{COST_LABELS[category] ?? category}</dt>
              <dd className="font-medium text-slate-900">{money(amount)}</dd>
              <div className="col-span-2 h-1.5 rounded-full bg-slate-100">
                <div
                  className="h-1.5 rounded-full bg-brand-600"
                  style={{ width: `${(amount / plan.total) * 100}%` }}
                />
              </div>
            </div>
          ))}
        </dl>

        {plan.alternatives.length > 0 && (
          <p className="mt-5 text-sm text-slate-600">
            The same trip in another class:{' '}
            {plan.alternatives
              .map((other) => `${COMFORT[other.comfort]} ${money(other.total)}`)
              .join(', ')}
          </p>
        )}
      </Card>

      {plan.warnings.length > 0 && (
        <Notice tone="warning">
          <ul className="space-y-1">
          {plan.warnings.map((warning) => (
            <li key={warning}>{warning}</li>
          ))}
        </ul>
        </Notice>
      )}

      <TripMap points={points} />

      {plan.days.map((day) => (
        <DayCard
          key={day.number}
          number={day.number}
          title={day.title}
          date={day.date}
          weather={
            day.weather
              ? `${day.weather.summary}, ${day.weather.minCelsius} to ${day.weather.maxCelsius} °C, ${day.weather.rainChancePercent}% chance of rain`
              : undefined
          }
          entries={day.items.map((item) => ({
            key: `${item.start}-${item.title}`,
            start: item.start,
            type: item.type,
            title: item.title,
            note: item.note,
            cost: item.cost,
          }))}
        />
      ))}

      <p className="text-sm text-slate-600">
        All times and prices are estimates, not live offers. You see the real ones
        on the website where you book.
      </p>
    </div>
  )
}

export default PlanView
