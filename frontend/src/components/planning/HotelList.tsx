import { Accessibility, Check, ExternalLink, MapPin } from 'lucide-react'
import { useState } from 'react'

import { usually } from '../../lib/estimates'
import { dateRange, money } from '../../lib/format'
import type { Comfort, HotelOption } from '../../types/planning'
import HotelFacts from '../hotels/HotelFacts'
import HotelQuestions from '../hotels/HotelQuestions'
import { Hint, primaryButton, textButton } from '../ui/basics'
import { Mark, OptionControls, OptionList } from './OptionControls'

const LEVELS: [Comfort, string][] = [
  ['BUDGET', 'Low cost'],
  ['STANDARD', 'Standard'],
  ['PREMIUM', 'Luxury'],
]

const SORTS = {
  best: 'Best for this trip',
  price: 'Lowest price',
  near: 'Nearest to the centre',
}

type Sort = keyof typeof SORTS

const ORDER: Record<Exclude<Sort, 'best'>, (a: HotelOption, b: HotelOption) => number> = {
  price: (a, b) => a.price - b.price,
  near: (a, b) => a.kilometres - b.kilometres,
}

const nights = (count: number) => (count === 1 ? '1 night' : `${count} nights`)
const rooms = (count: number) => (count === 1 ? '1 room' : `${count} rooms`)

interface HotelListProps {
  hotels: HotelOption[]
  hasChildren: boolean
  onChoose: (id: string) => void
}

/** Hotels near the destination, with the price for the whole stay. */
function HotelList({ hotels, hasChildren, onChoose }: HotelListProps) {
  const [comfort, setComfort] = useState<Comfort | 'ALL'>('ALL')
  const [sort, setSort] = useState<Sort>('best')

  if (hotels.length === 0) return <Hint>We found no hotels here.</Hint>

  const [cheapest, second] = hotels.toSorted(ORDER.price)
  // Most hotels are only known as normal ones, with the same price. Then none of them is the cheapest.
  const lowest = cheapest.price < (second?.price ?? 0) ? cheapest : null
  const [nearest] = hotels.toSorted(ORDER.near)
  const matching = hotels.filter((hotel) => comfort === 'ALL' || hotel.comfort === comfort)
  const shown = sort === 'best' ? matching : matching.toSorted(ORDER[sort])
  const [stay] = hotels

  return (
    <>
      <p className="font-medium text-slate-900">
        {dateRange(stay.checkIn, stay.checkOut)}, {nights(stay.nights)}, {rooms(stay.rooms)}
      </p>
      <p className="text-slate-600">
        Address, phone number and what a hotel has come from an open map. For many hotels it knows only the name.
        Photos, reviews, room types and the rules for cancelling are behind the links.
      </p>
      <HotelQuestions hasChildren={hasChildren} />
      <OptionControls
        filters={[
          ['ALL', 'All'],
          ...LEVELS.filter(([level]) => hotels.some((hotel) => hotel.comfort === level)),
        ]}
        filter={comfort}
        onFilter={setComfort}
        sorts={SORTS}
        sort={sort}
        onSort={setSort}
      />
      <OptionList key={`${comfort}-${sort}`}>
        {shown.map((hotel) => (
          <li
            key={hotel.id}
            className={`flex flex-wrap justify-between gap-x-6 gap-y-3 rounded-2xl border p-4 sm:p-5 ${
              hotel.chosen ? 'border-brand-700 bg-brand-50' : 'border-slate-200 bg-white'
            }`}
          >
            <div className="min-w-0 flex-1 basis-56">
              <h3 className="text-lg font-semibold leading-snug text-slate-900">{hotel.name}</h3>
              <p className="mt-1 text-slate-700">
                {hotel.comfortKnown
                  ? LEVELS.find(([level]) => level === hotel.comfort)?.[1]
                  : 'We do not know how simple or how fine it is'}
              </p>
              <p className="flex items-center gap-1.5 text-slate-600">
                <MapPin aria-hidden className="size-4 shrink-0" />
                {hotel.kilometres < 1
                  ? 'Less than 1 km from the centre'
                  : `${hotel.kilometres} km from the centre`}
              </p>
              {hotel.stepFree && (
                <p className="flex items-center gap-1.5 text-slate-600">
                  <Accessibility aria-hidden className="size-4 shrink-0" />
                  No steps, says the map
                </p>
              )}
              <HotelFacts about={hotel.about} name={hotel.name} />
              <div className="mt-1 flex flex-wrap gap-x-6">
                <a
                  href={hotel.reviewsUrl}
                  target="_blank"
                  rel="noopener noreferrer"
                  aria-label={`Photos and reviews of ${hotel.name} on Google Maps, opens in a new tab`}
                  className={`${textButton} min-h-11`}
                >
                  Photos and reviews
                  <ExternalLink aria-hidden className="size-4" />
                </a>
                <a
                  href={hotel.priceUrl}
                  target="_blank"
                  rel="noopener noreferrer"
                  aria-label={`Rooms and real prices of ${hotel.name} on Booking.com, opens in a new tab`}
                  className={`${textButton} min-h-11`}
                >
                  Rooms and real prices
                  <ExternalLink aria-hidden className="size-4" />
                </a>
              </div>
            </div>
            <div className="flex w-full flex-wrap items-center justify-between gap-3 sm:w-auto sm:flex-col sm:items-end">
              <div className="sm:text-right">
                <p className="text-xl font-bold text-slate-900">{money(hotel.price)}</p>
                {hotel.range && <p className="text-slate-600">{usually(hotel.range)}</p>}
                <p className="text-sm text-slate-600">{money(hotel.perNight)} for each night</p>
                <div className="mt-1 flex flex-wrap gap-1 sm:justify-end">
                  {hotel === lowest && <Mark>Cheapest</Mark>}
                  {hotel === nearest && <Mark>Nearest</Mark>}
                </div>
              </div>
              {hotel.chosen ? (
                <p className="flex min-h-11 items-center gap-1.5 font-semibold text-brand-800">
                  <Check aria-hidden className="size-5" />
                  In your plan
                </p>
              ) : (
                <button
                  type="button"
                  aria-label={`Choose ${hotel.name}`}
                  onClick={() => onChoose(hotel.id)}
                  className={primaryButton}
                >
                  Choose
                </button>
              )}
            </div>
          </li>
        ))}
      </OptionList>
    </>
  )
}

export default HotelList
