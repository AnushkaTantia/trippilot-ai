import { ArrowLeft, ArrowRight } from 'lucide-react'
import { useId, useMemo, useRef, useState, type ReactNode } from 'react'

import { useSightPhotos } from '../../hooks/useSightPhotos'
import { money } from '../../lib/format'
import { mapViewOf, sightsOf, type Stop, type TripDay } from '../../lib/tripDays'
import { today } from '../../lib/trips'
import { secondaryButton } from '../ui/basics'
import DayOverview from './DayOverview'
import DayTabs, { WHOLE_TRIP } from './DayTabs'
import DayTimeline from './DayTimeline'
import TripMap from './TripMap'

interface TripDaysProps {
  town: string
  /** Wrap in useMemo: new days move the map and look up photos again. */
  days: TripDay[]
  total: number
  /** The next step, as one button. On a phone it stays at the bottom of the screen. */
  action: ReactNode
  /** The price and everything that belongs to it */
  price: ReactNode
  renderExtra?: (stop: Stop) => ReactNode
  renderDayAction?: (day: TripDay) => ReactNode
}

/**
 * The days of a trip with a map and the price. With enough space these stay beside the days,
 * otherwise the map is above the day and the price below it.
 */
function TripDays({
  town,
  days,
  total,
  action,
  price,
  renderExtra,
  renderDayAction,
}: TripDaysProps) {
  const id = useId()
  const [selected, setSelected] = useState(
    // During the trip, today is what people want to see.
    () => days.find(({ date }) => date === today())?.number ?? WHOLE_TRIP,
  )
  const [asked, setAsked] = useState<{ key: string } | null>(null)
  const top = useRef<HTMLDivElement>(null)
  const map = useRef<HTMLDivElement>(null)

  // A changed plan can have fewer days.
  const index = days.findIndex(({ number }) => number === selected)
  const day = days[index] ?? null
  const view = useMemo(() => mapViewOf(days, day), [days, day])
  const { photos } = useSightPhotos(town, useMemo(() => sightsOf(days), [days]))

  function select(number: number) {
    setSelected(number)
    setAsked(null)
  }

  function open(number: number) {
    select(number)
    top.current?.scrollIntoView({ block: 'start' })
  }

  function showOnMap({ key }: Stop) {
    setAsked({ key })
    map.current?.scrollIntoView({ block: 'nearest' })
  }

  const previous = days[index - 1]
  const next = day ? days[index + 1] : days[0]

  return (
    <div ref={top} className="@container scroll-mt-18">
      <div className="flex flex-col gap-5 @4xl:grid @4xl:grid-cols-[minmax(0,1fr)_21rem] @4xl:items-start @4xl:gap-6">
        <div className="contents @4xl:block">
          <div className="sticky top-18 z-20 order-1 -mx-1 bg-slate-50">
            <DayTabs id={id} days={days} selected={day?.number ?? WHOLE_TRIP} onSelect={select} />
          </div>
          <div
            id={`${id}-day`}
            role="tabpanel"
            aria-labelledby={`${id}-tab-${day?.number ?? WHOLE_TRIP}`}
            className="order-3 @4xl:mt-3"
          >
            {day ? (
              <DayTimeline
                day={day}
                photos={photos}
                onShowOnMap={showOnMap}
                renderExtra={renderExtra}
                action={renderDayAction?.(day)}
              />
            ) : (
              <DayOverview days={days} photos={photos} onSelect={open} />
            )}
            <div className="mt-4 flex flex-wrap justify-between gap-3">
              {day && (
                <button
                  type="button"
                  onClick={() => open(previous?.number ?? WHOLE_TRIP)}
                  className={secondaryButton}
                >
                  <ArrowLeft aria-hidden className="size-5" />
                  {previous ? `Day ${previous.number}` : 'Whole trip'}
                </button>
              )}
              {next && (
                <button
                  type="button"
                  onClick={() => open(next.number)}
                  className={`${secondaryButton} ml-auto`}
                >
                  {day ? `Day ${next.number}` : 'Start with day 1'}
                  <ArrowRight aria-hidden className="size-5" />
                </button>
              )}
            </div>
          </div>
        </div>

        <div className="contents @4xl:sticky @4xl:top-22 @4xl:block @4xl:max-h-[calc(100dvh-6.5rem)] @4xl:space-y-4 @4xl:overflow-y-auto">
          <div ref={map} className="order-2 scroll-mt-40 @4xl:scroll-mt-0">
            <TripMap view={view} asked={asked} />
          </div>
          <div className="order-4">{price}</div>
        </div>

        <div className="sticky bottom-20 z-30 order-5 flex items-center justify-between gap-3 rounded-2xl bg-brand-900 p-3 pl-5 text-white shadow-xl md:bottom-6 @4xl:hidden">
          <p>
            <span className="block text-sm text-brand-100">Estimated cost</span>
            <span className="block text-xl font-bold leading-tight">{money(total)}</span>
          </p>
          {action}
        </div>
      </div>
    </div>
  )
}

export default TripDays
