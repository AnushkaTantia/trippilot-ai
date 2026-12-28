import { CloudSun, MapPin, Navigation } from 'lucide-react'
import type { ReactNode } from 'react'

import { money, shortDate, time } from '../../lib/format'
import {
  directionsTo,
  isVisit,
  kindOf,
  numberStops,
  sightId,
  type Stop,
  type TripDay,
} from '../../lib/tripDays'
import type { SightPhoto } from '../../types/destination'
import SightImage, { PhotoCredit } from '../destinations/SightImage'
import { textButton } from '../ui/basics'
import { TypeIcon } from './icons'

interface DayTimelineProps {
  day: TripDay
  photos: Record<string, SightPhoto>
  onShowOnMap: (stop: Stop) => void
  /** For example buttons to vote */
  renderExtra?: (stop: Stop) => ReactNode
  /** For example a button to change the day */
  action?: ReactNode
}

/** One day as a route: every stop on one line, from morning to night. */
function DayTimeline({ day, photos, onShowOnMap, renderExtra, action }: DayTimelineProps) {
  const { number, title, date, weather, stops } = day
  const numbers = numberStops(day)
  const cost = stops.reduce((sum, stop) => sum + (stop.cost ?? 0), 0)

  return (
    <section className="rounded-2xl border border-slate-200 bg-white p-5 sm:p-6">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <h3 className="min-w-0 flex-1 basis-60 text-2xl font-bold tracking-tight text-slate-900">
          Day {number}
          {title && `: ${title}`}
        </h3>
        {action}
      </div>
      <p className="mt-1 text-slate-600">
        {shortDate(date)}
        {cost > 0 && `, about ${money(cost)}`}
      </p>
      {weather && (
        <p className="mt-1 flex items-start gap-1.5 text-slate-600">
          <CloudSun aria-hidden className="mt-0.5 size-5 shrink-0" />
          {weather}
        </p>
      )}
      {stops.length === 0 && <p className="mt-4 text-slate-600">On the way.</p>}

      <ol className="mt-6">
        {stops.map((stop, index) => {
          const { place } = stop
          const stopNumber = numbers.get(stop.key)
          const photo = place && isVisit(stop) ? photos[sightId(place)] : undefined
          return (
            <li key={stop.key} className="relative flex gap-3 pb-6 last:pb-0 sm:gap-4">
              {index < stops.length - 1 && (
                <span
                  aria-hidden
                  className="absolute bottom-0 left-[4.55rem] top-9 w-0.5 bg-slate-200 sm:left-[4.8rem]"
                />
              )}
              <span className="w-11 shrink-0 pt-1.5 text-base tabular-nums text-slate-600">
                {stop.start && time(stop.start)}
              </span>
              {stopNumber ? (
                <span className="flex size-9 shrink-0 items-center justify-center rounded-full bg-accent-700 text-lg font-bold text-white">
                  <span className="sr-only">Stop </span>
                  {stopNumber}
                </span>
              ) : (
                <TypeIcon type={kindOf(stop)} />
              )}
              <div className="min-w-0 flex-1 pt-1.5">
                <div className="flex flex-wrap justify-between gap-x-4">
                  <p
                    className={`min-w-0 flex-1 basis-40 text-lg font-semibold leading-snug ${
                      stop.isSkipped ? 'text-slate-600 line-through' : 'text-slate-900'
                    }`}
                  >
                    {stop.title}
                  </p>
                  {stop.cost != null && (stop.cost > 0 || isVisit(stop)) && (
                    <p className="shrink-0 tabular-nums text-slate-800">{money(stop.cost)}</p>
                  )}
                </div>
                {stop.note && <p className="text-sm text-slate-600">{stop.note}</p>}
                {photo && (
                  <figure className="mt-3 max-w-md">
                    <SightImage photo={photo} className="aspect-video w-full rounded-xl" />
                    <figcaption className="mt-1 truncate text-xs text-slate-600">
                      Photo: <PhotoCredit photo={photo} />
                    </figcaption>
                  </figure>
                )}
                {place && (stopNumber || stop.type === 'STAY') && (
                  <div className="mt-1.5 flex flex-wrap gap-x-5 text-sm">
                    <button
                      type="button"
                      aria-label={`Show ${place.name} on the map`}
                      onClick={() => onShowOnMap(stop)}
                      className={`${textButton} min-h-9`}
                    >
                      <MapPin aria-hidden className="size-4" />
                      Map
                    </button>
                    <a
                      href={directionsTo(place)}
                      target="_blank"
                      rel="noopener noreferrer"
                      aria-label={`Directions to ${place.name}, opens Google Maps`}
                      className={`${textButton} min-h-9`}
                    >
                      <Navigation aria-hidden className="size-4" />
                      Directions
                    </a>
                  </div>
                )}
                {renderExtra?.(stop)}
              </div>
            </li>
          )
        })}
      </ol>
    </section>
  )
}

export default DayTimeline
