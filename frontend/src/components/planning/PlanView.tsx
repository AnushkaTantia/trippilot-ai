import { ArrowLeftRight, CloudSun, HeartHandshake } from 'lucide-react'
import { useMemo, useState, type ReactNode, type Ref } from 'react'

import { itemOf, type ChoiceActions, type ChoicePart } from '../../lib/choices'
import { findDestination } from '../../lib/destinations'
import { dateRange, money } from '../../lib/format'
import { needsText, party } from '../../lib/needs'
import type { Stop, TripDay } from '../../lib/tripDays'
import type { Comfort, PlanDay, PlanItem, TripPlan } from '../../types/planning'
import DestinationPhoto from '../destinations/DestinationPhoto'
import PriceCard from '../trip/PriceCard'
import TripDays from '../trip/TripDays'
import { Notice, textButton } from '../ui/basics'
import PlanChoices from './PlanChoices'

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

function climateText({ minCelsius, maxCelsius, rainyDaysInTen }: NonNullable<TripPlan['climate']>) {
  const rain =
    rainyDaysInTen <= 1 ? 'little rain' : `rain on about ${rainyDaysInTen} of 10 days`
  return `Usually ${minCelsius} to ${maxCelsius} °C at this time of year, ${rain}`
}

const keyOf = ({ start, title }: PlanItem) => `${start}-${title}`

const toTripDay = (day: PlanDay): TripDay => ({
  number: day.number,
  date: day.date,
  title: day.title,
  weather: weatherText(day.weather),
  stops: day.items.map((item) => ({ ...item, key: keyOf(item) })),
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
  /** Left out for a saved plan, which cannot be changed here. */
  choices?: ChoiceActions
}

function PlanView({ plan, titleRef, changeButton, action, actionNote, choices }: PlanViewProps) {
  const destination = findDestination(plan.destination.name)
  const { startDate, endDate, travelers, budget, needs } = plan.request
  const plannedFor = needsText(needs)
  const days = useMemo(() => plan.days.map(toTripDay), [plan])
  const [open, setOpen] = useState<ChoicePart | null>(null)

  function renderChange({ key }: Stop) {
    const part = (['outbound', 'inbound', 'hotel'] as const).find((one) => {
      const item = itemOf(plan, one)
      return item && keyOf(item) === key
    })
    return (
      part && (
        <button
          type="button"
          aria-label={part === 'hotel' ? 'Compare hotels' : 'Compare trains, flights and cabs'}
          onClick={() => setOpen(part)}
          className={`${textButton} min-h-9 text-sm`}
        >
          <ArrowLeftRight aria-hidden className="size-4" />
          Compare and change
        </button>
      )
    )
  }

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
              {dateRange(startDate, endDate)}, {party(travelers, needs.childAges)},{' '}
              {COMFORT[plan.comfort]}
            </p>
            {plannedFor && (
              <p className="mt-1 flex items-start gap-1.5 text-slate-600">
                <HeartHandshake aria-hidden className="mt-0.5 size-5 shrink-0" />
                Planned for {plannedFor}
              </p>
            )}
            {plan.climate && (
              <p className="mt-1 flex items-start gap-1.5 text-slate-600">
                <CloudSun aria-hidden className="mt-0.5 size-5 shrink-0" />
                {climateText(plan.climate)}
              </p>
            )}
          </div>
          {changeButton}
        </div>
      </header>

      {plan.warnings.length > 0 && (
        <Notice tone="warning">
          <p className="font-semibold">Good to know</p>
          <ul className="mt-1 list-disc space-y-1 pl-5">
            {plan.warnings.map((warning) => (
              <li key={warning}>{warning}</li>
            ))}
          </ul>
        </Notice>
      )}

      {choices && <PlanChoices plan={plan} actions={choices} open={open} onOpen={setOpen} />}

      <TripDays
        town={plan.destination.name}
        days={days}
        total={plan.total}
        action={action}
        renderExtra={choices && renderChange}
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
        where you book. Entry fees and opening hours can change, so check them before you go.
      </p>
    </div>
  )
}

export default PlanView
