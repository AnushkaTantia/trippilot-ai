import { ChevronRight, CloudSun } from 'lucide-react'
import { Fragment } from 'react'

import { shortDate } from '../../lib/format'
import { isVisit, kindOf, sightId, type TripDay } from '../../lib/tripDays'
import type { SightPhoto } from '../../types/destination'
import SightImage, { PhotoCredit } from '../destinations/SightImage'
import { TypeIcon } from './icons'

interface DayOverviewProps {
  days: TripDay[]
  photos: Record<string, SightPhoto>
  onSelect: (day: number) => void
}

function photoOf(day: TripDay, photos: Record<string, SightPhoto>): SightPhoto | undefined {
  return day.stops
    .filter(isVisit)
    .map(({ place }) => place && photos[sightId(place)])
    .find((photo) => photo != null)
}

function summaryOf(day: TripDay): string {
  const visits = day.stops.filter(isVisit).length
  if (visits > 0) return visits === 1 ? '1 place to see' : `${visits} places to see`
  return day.stops.length > 0 ? '' : 'On the way'
}

/** Every day in one line. A click opens the day. */
function DayOverview({ days, photos, onSelect }: DayOverviewProps) {
  const rows = days.map((day) => ({ day, photo: photoOf(day, photos) }))
  const credits = [
    ...new Map(rows.flatMap(({ photo }) => (photo ? [[photo.url, photo] as const] : []))).values(),
  ]

  return (
    <>
      <ol className="space-y-3">
        {rows.map(({ day, photo }) => (
          <li key={day.number}>
            <button
              type="button"
              onClick={() => onSelect(day.number)}
              className="flex w-full items-center gap-4 rounded-2xl border border-slate-200 bg-white p-3 text-left transition hover:border-brand-600"
            >
              {photo ? (
                <SightImage photo={photo} className="h-20 w-24 shrink-0 rounded-xl sm:h-24 sm:w-36" />
              ) : (
                <span className="flex h-20 w-24 shrink-0 items-center justify-center rounded-xl bg-slate-50 sm:h-24 sm:w-36">
                  <TypeIcon
                    type={kindOf(
                      day.stops.find(isVisit) ??
                        day.stops.find(({ type }) => type === 'TRAVEL') ??
                        day.stops[0] ?? { type: 'TRAVEL', title: '' },
                    )}
                    isLarge
                  />
                </span>
              )}
              <span className="min-w-0 flex-1">
                <span className="block text-sm text-slate-600">
                  Day {day.number}, {shortDate(day.date)}
                </span>
                <span className="block text-lg font-semibold leading-snug text-slate-900">
                  {day.title ?? `Day ${day.number}`}
                </span>
                {summaryOf(day) && (
                  <span className="mt-0.5 block text-sm text-slate-600">{summaryOf(day)}</span>
                )}
                {day.weather && (
                  <span className="mt-0.5 flex items-start gap-1.5 text-sm text-slate-600">
                    <CloudSun aria-hidden className="mt-0.5 size-4 shrink-0" />
                    {day.weather}
                  </span>
                )}
              </span>
              <ChevronRight aria-hidden className="size-5 shrink-0 text-slate-500" />
            </button>
          </li>
        ))}
      </ol>
      {credits.length > 0 && (
        <p className="mt-3 text-xs text-slate-600">
          Photos:{' '}
          {credits.map((photo, index) => (
            <Fragment key={photo.url}>
              {index > 0 && '; '}
              <PhotoCredit photo={photo} />
            </Fragment>
          ))}
        </p>
      )}
    </>
  )
}

export default DayOverview
