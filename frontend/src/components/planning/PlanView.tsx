import { useMemo } from 'react'

import { money, shortDate, time } from '../../lib/format'
import type { TripPlan } from '../../types/planning'
import { iconFor } from '../trip/icons'
import TripMap from '../trip/TripMap'
import { Card } from '../ui/basics'

const COST_LABELS: Record<string, string> = {
  TRANSPORT: 'Getting there and back',
  STAY: 'Hotel',
  LOCAL_TRAVEL: 'Local cabs',
  FOOD: 'Food',
  ACTIVITIES: 'Entry fees',
}

function PlanView({ plan }: { plan: TripPlan }) {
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
        <div className="flex flex-wrap items-start justify-between gap-4">
          <div>
            <h2 className="text-xl font-bold text-slate-900">{plan.title}</h2>
            <p className="mt-1 text-sm text-slate-500">
              {shortDate(plan.request.startDate)} – {shortDate(plan.request.endDate)}
              {' · '}
              {plan.request.travelers}{' '}
              {plan.request.travelers === 1 ? 'traveller' : 'travellers'}
              {' · '}
              {plan.comfort.toLowerCase()} comfort
            </p>
          </div>
          <div className="sm:text-right">
            <p className="text-2xl font-bold text-slate-900">{money(plan.total)}</p>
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
              className="grid grid-cols-[1fr_auto] items-center gap-x-3 gap-y-1 text-sm"
            >
              <dt className="text-slate-600">{COST_LABELS[category] ?? category}</dt>
              <dd className="font-medium text-slate-900">{money(amount)}</dd>
              <div className="col-span-2 h-1.5 rounded-full bg-slate-100">
                <div
                  className="h-1.5 rounded-full bg-sky-500"
                  style={{ width: `${(amount / plan.total) * 100}%` }}
                />
              </div>
            </div>
          ))}
        </dl>

        {plan.alternatives.length > 0 && (
          <p className="mt-4 text-sm text-slate-500">
            Same trip with other comfort levels:{' '}
            {plan.alternatives
              .map((other) => `${other.comfort.toLowerCase()} ${money(other.total)}`)
              .join(', ')}
          </p>
        )}
      </Card>

      {plan.warnings.length > 0 && (
        <ul className="space-y-1 rounded-2xl border border-amber-200 bg-amber-50 p-4 text-sm text-amber-900">
          {plan.warnings.map((warning) => (
            <li key={warning}>{warning}</li>
          ))}
        </ul>
      )}

      <TripMap points={points} />

      {plan.days.map((day) => (
        <Card key={day.number}>
          <div className="flex flex-wrap items-baseline justify-between gap-2">
            <h3 className="font-semibold text-slate-900">
              Day {day.number}: {day.title}
            </h3>
            <p className="text-sm text-slate-500">
              {shortDate(day.date)}
              {day.weather &&
                ` · ${day.weather.summary}, ${day.weather.minCelsius}–${day.weather.maxCelsius} °C, ${day.weather.rainChancePercent}% rain`}
            </p>
          </div>
          {day.items.length === 0 && (
            <p className="mt-3 text-sm text-slate-500">On the way.</p>
          )}
          <ol className="mt-4 space-y-4">
            {day.items.map((item) => (
              <li key={`${item.start}-${item.title}`} className="flex gap-3 text-sm">
                <span className="w-11 shrink-0 pt-0.5 font-medium tabular-nums text-slate-500">
                  {time(item.start)}
                </span>
                <span aria-hidden>{iconFor(item.type)}</span>
                <div className="min-w-0 flex-1">
                  <p className="font-medium text-slate-900">{item.title}</p>
                  {item.note && <p className="text-slate-500">{item.note}</p>}
                </div>
                {item.cost > 0 && (
                  <span className="shrink-0 text-right text-slate-700">
                    {money(item.cost)}
                    {item.costSource === 'ESTIMATE' && (
                      <span className="block text-xs text-slate-400">estimate</span>
                    )}
                  </span>
                )}
              </li>
            ))}
          </ol>
        </Card>
      ))}

      <p className="text-xs text-slate-500">
        Trains, flights, rooms, cabs and tables come from a simulated travel
        provider. No real booking is made.
      </p>
    </div>
  )
}

export default PlanView
