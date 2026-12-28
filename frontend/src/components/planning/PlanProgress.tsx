import { Check, Circle, LoaderCircle } from 'lucide-react'
import { useEffect, useState } from 'react'

import type { PlanInProgress } from '../../hooks/usePlanning'
import { findDestination } from '../../lib/destinations'
import { dateRange } from '../../lib/format'
import { party } from '../../lib/needs'
import type { PlanStep } from '../../types/planning'
import DestinationPhoto from '../destinations/DestinationPhoto'

const STEPS: [PlanStep, string][] = [
  ['TOWNS', 'Finding your towns'],
  ['HOTELS', 'Looking for hotels'],
  ['SIGHTS', 'Choosing sights and restaurants'],
  ['TRAVEL', 'Comparing trains, buses, flights and cabs'],
  ['COSTS', 'Adding up the costs'],
]

const SLOW_AFTER_MS = 8000

/** What the server is doing right now, step by step. */
function PlanProgress({ request, step }: PlanInProgress) {
  const [isSlow, setIsSlow] = useState(false)
  const destination = findDestination(request.destination)
  const current = STEPS.findIndex(([name]) => name === step)

  useEffect(() => {
    const timer = setTimeout(() => setIsSlow(true), SLOW_AFTER_MS)
    return () => clearTimeout(timer)
  }, [])

  return (
    <section className="mx-auto max-w-2xl overflow-hidden rounded-2xl border border-slate-200 bg-white">
      {destination && (
        <DestinationPhoto
          destination={destination}
          sizes="(min-width: 672px) 672px, 100vw"
          className="h-40 w-full sm:h-52"
        />
      )}
      <div className="p-6 sm:p-8">
        <h2 className="text-2xl font-bold tracking-tight">
          Planning your trip to {request.destination}
        </h2>
        <p className="mt-1 text-slate-600">
          From {request.origin}, {dateRange(request.startDate, request.endDate)},{' '}
          {party(request.travelers, request.needs.childAges)}
        </p>
        <p role="status" className="sr-only">
          {STEPS[current][1]}
        </p>
        <ol className="mt-6 space-y-4">
          {STEPS.map(([name, text], index) => (
            <li
              key={name}
              aria-current={index === current ? 'step' : undefined}
              className={`flex items-center gap-3 text-lg ${
                index === current
                  ? 'font-semibold text-slate-900'
                  : index < current
                    ? 'text-slate-700'
                    : 'text-slate-500'
              }`}
            >
              {index < current ? (
                <Check aria-hidden className="size-6 text-emerald-700" />
              ) : index === current ? (
                <LoaderCircle aria-hidden className="size-6 animate-spin text-brand-700" />
              ) : (
                <Circle aria-hidden className="size-6 text-slate-300" />
              )}
              {text}
              {index < current && <span className="sr-only">, done</span>}
            </li>
          ))}
        </ol>
        {isSlow && (
          <p role="status" className="mt-6 text-slate-600">
            Still working. The first plan for a town can take up to a minute, because we look up
            its hotels and sights.
          </p>
        )}
      </div>
    </section>
  )
}

export default PlanProgress
