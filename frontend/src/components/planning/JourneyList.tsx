import { ArrowRight, Check, ExternalLink } from 'lucide-react'
import { useState } from 'react'

import { usually } from '../../lib/estimates'
import { duration, money, shortDate, time } from '../../lib/format'
import type { Fare, JourneyOption } from '../../types/planning'
import { TypeIcon } from '../trip/icons'
import { TrainChecks, TrainNames } from '../trip/Trains'
import { Hint, inputClass, textButton } from '../ui/basics'
import { Mark, OptionControls, OptionList } from './OptionControls'

const TYPES: [JourneyOption['type'], string][] = [
  ['TRAIN', 'Trains'],
  ['BUS', 'Buses'],
  ['FLIGHT', 'Flights'],
  ['CAB', 'Cabs'],
]

const NAMES: Record<JourneyOption['type'], string> = {
  TRAIN: 'Train',
  BUS: 'Bus',
  FLIGHT: 'Flight',
  CAB: 'Cab the whole way',
}

const SORTS = {
  best: 'Best for this trip',
  price: 'Lowest price',
  fast: 'Shortest time',
  early: 'Leaves first',
}

type Sort = keyof typeof SORTS

const cheapest = ({ fares }: JourneyOption) => Math.min(...fares.map(({ price }) => price))

const ORDER: Record<Exclude<Sort, 'best'>, (a: JourneyOption, b: JourneyOption) => number> = {
  price: (a, b) => cheapest(a) - cheapest(b),
  fast: (a, b) => a.doorToDoorMinutes - b.doorToDoorMinutes,
  early: (a, b) => a.departure.localeCompare(b.departure),
}

interface FareButtonProps {
  fare: Fare
  /** What the plan has now */
  current: number | undefined
  onChoose: () => void
}

function FareButton({ fare, current, onChoose }: FareButtonProps) {
  const difference = current === undefined ? 0 : Math.round(fare.price - current)
  return (
    <button
      type="button"
      disabled={fare.chosen}
      onClick={onChoose}
      className={`flex min-h-16 flex-col items-start rounded-xl border px-4 py-2.5 text-left transition ${
        fare.chosen
          ? 'border-brand-700 bg-brand-50'
          : 'border-slate-300 bg-white hover:border-brand-600 hover:bg-brand-50/50 disabled:opacity-60'
      }`}
    >
      <span className="text-slate-700">{fare.name}</span>
      <span className="text-lg font-bold text-slate-900">{money(fare.price)}</span>
      {fare.range && <span className="text-sm text-slate-600">{usually(fare.range)}</span>}
      {fare.chosen ? (
        <span className="flex items-center gap-1 text-sm font-semibold text-brand-800">
          <Check aria-hidden className="size-4" />
          In your plan
        </span>
      ) : (
        <span className="text-sm text-slate-600">
          {difference === 0
            ? 'Choose this'
            : `${money(Math.abs(difference))} ${difference < 0 ? 'less' : 'more'}`}
        </span>
      )}
    </button>
  )
}

interface JourneyListProps {
  journeys: JourneyOption[]
  onChoose: (key: string) => void
}

/** Trains, buses, flights and rides, with a price for each class. */
function JourneyList({ journeys, onChoose }: JourneyListProps) {
  const [type, setType] = useState<JourneyOption['type'] | 'ALL'>('ALL')
  const [sort, setSort] = useState<Sort>('best')
  const [day, setDay] = useState('')

  if (journeys.length === 0) {
    return <Hint>We found no other way to travel that fits your dates.</Hint>
  }

  // Trains often cost the same. The mark goes to the best of them, so that it still means something.
  const [lowest] = journeys.toSorted(ORDER.price)
  const [shortest] = journeys.toSorted(ORDER.fast)
  const days = [...new Set(journeys.map(({ departure }) => departure.slice(0, 10)))].sort()
  const current = journeys.flatMap(({ fares }) => fares).find(({ chosen }) => chosen)?.price
  const matching = journeys.filter(
    (journey) => (type === 'ALL' || journey.type === type) && journey.departure.startsWith(day),
  )
  const shown = sort === 'best' ? matching : matching.toSorted(ORDER[sort])

  return (
    <>
      <OptionControls
        filters={[
          ['ALL', 'All'],
          ...TYPES.filter(([value]) => journeys.some((journey) => journey.type === value)),
        ]}
        filter={type}
        onFilter={setType}
        sorts={SORTS}
        sort={sort}
        onSort={setSort}
      >
        {days.length > 1 && (
          <label className="flex items-center gap-2 text-slate-700">
            Day
            <select
              value={day}
              onChange={(event) => setDay(event.target.value)}
              className={`${inputClass} w-auto`}
            >
              <option value="">Any day</option>
              {days.map((value) => (
                <option key={value} value={value}>
                  {shortDate(value)}
                </option>
              ))}
            </select>
          </label>
        )}
      </OptionControls>
      {shown.length === 0 && <Hint>Nothing fits this. Choose another day, or show all.</Hint>}
      <OptionList key={`${type}-${sort}-${day}`}>
        {shown.map((journey) => {
          const { departure, arrival } = journey
          const isLater = departure.slice(0, 10) !== arrival.slice(0, 10)
          return (
            <li
              key={`${journey.type}-${departure}`}
              className="rounded-2xl border border-slate-200 bg-white p-4 sm:p-5"
            >
              <div className="flex items-start gap-3 sm:gap-4">
                <TypeIcon type={journey.type} isLarge />
                <div className="min-w-0 flex-1">
                  <h3 className="flex flex-wrap items-center gap-x-2 text-xl font-bold tabular-nums text-slate-900">
                    <span className="sr-only">{NAMES[journey.type]}, leaves </span>
                    {time(departure)}
                    <ArrowRight aria-hidden className="size-5 text-slate-500" />
                    <span className="sr-only">arrives </span>
                    {time(arrival)}
                    {isLater && (
                      <span className="text-base font-medium text-slate-700">
                        on {shortDate(arrival)}
                      </span>
                    )}
                  </h3>
                  <TrainNames trains={journey.trains} />
                  <p className="text-slate-700">
                    {NAMES[journey.type]}, {journey.from} to {journey.to}, {shortDate(departure)}
                  </p>
                  <p className="text-slate-600">
                    {duration(journey.minutes)}
                    {journey.type !== 'CAB' &&
                      `, about ${duration(Math.round(journey.doorToDoorMinutes / 15) * 15)} from door to door`}
                  </p>
                  {journey.type === 'FLIGHT' && !journey.isDirect && (
                    <p className="text-slate-600">Usually no direct flight, you change once</p>
                  )}
                </div>
                <div className="flex shrink-0 flex-col items-end gap-1">
                  {journey === lowest && <Mark>Cheapest</Mark>}
                  {journey === shortest && <Mark>Fastest</Mark>}
                </div>
              </div>
              <div className="mt-4 grid grid-cols-[repeat(auto-fit,minmax(11rem,1fr))] gap-3">
                {journey.fares.map((fare) => (
                  <FareButton
                    key={fare.key}
                    fare={fare}
                    current={current}
                    onChoose={() => onChoose(fare.key)}
                  />
                ))}
              </div>
              {journey.trains.length > 0 && (
                <div className="mt-2 flex flex-wrap gap-x-6">
                  <TrainChecks trains={journey.trains} />
                </div>
              )}
              {journey.priceUrl && (
                <a
                  href={journey.priceUrl}
                  target="_blank"
                  rel="noopener noreferrer"
                  className={`${textButton} mt-2 min-h-11`}
                >
                  See real prices on Google Flights
                  <ExternalLink aria-hidden className="size-4" />
                  <span className="sr-only">(opens in a new tab)</span>
                </a>
              )}
            </li>
          )
        })}
      </OptionList>
    </>
  )
}

export default JourneyList
