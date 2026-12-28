import { X } from 'lucide-react'
import { useEffect, useRef, useState } from 'react'

import { useLoad } from '../../hooks/useLoad'
import { OWN, type ChoicePart } from '../../lib/choices'
import { shortDate } from '../../lib/format'
import type { Choices, TripOptions, TripPlan } from '../../types/planning'
import { Loading, Notice, Problem, secondaryButton } from '../ui/basics'
import HotelList from './HotelList'
import JourneyList from './JourneyList'
import OwnWay from './OwnWay'

interface CompareDialogProps {
  part: ChoicePart
  plan: TripPlan
  load: () => Promise<TripOptions>
  isSaving: boolean
  error: string | null
  onChoose: (choices: Choices) => void
  onClose: () => void
}

/** Everything that is possible for one part of the trip. It fills the screen of a phone. */
function CompareDialog({ part, plan, load, isSaving, error, onChoose, onClose }: CompareDialogProps) {
  const dialog = useRef<HTMLDialogElement>(null)
  // The options belong to the plan that was on the screen when this opened.
  const [loadOnce] = useState(() => load)
  const options = useLoad(loadOnce)
  const { startDate, endDate, travelers, choices } = plan.request

  useEffect(() => dialog.current?.showModal(), [])

  const from = part === 'inbound' ? plan.destination.name : plan.origin.name
  const to = part === 'inbound' ? plan.origin.name : plan.destination.name
  const title =
    part === 'hotel' ? `Hotels in ${plan.destination.name}` : `${from} to ${to}`

  function chooseJourney(key: string | null, ownTime: string | null = null) {
    onChoose(
      part === 'outbound'
        ? { ...choices, outbound: key, arriveAt: ownTime }
        : { ...choices, inbound: key, leaveAt: ownTime },
    )
  }

  function choose(key: string | null) {
    if (part === 'hotel') onChoose({ ...choices, hotel: key })
    else chooseJourney(key)
  }

  const ownWay = (
    <OwnWay
      isThere={part === 'outbound'}
      request={plan.request}
      onChoose={(ownTime) => chooseJourney(OWN, ownTime)}
    />
  )

  return (
    <dialog
      ref={dialog}
      aria-labelledby="compare-title"
      onCancel={(event) => {
        event.preventDefault()
        if (!isSaving) onClose()
      }}
      onMouseDown={(event) => {
        if (event.target === event.currentTarget && !isSaving) onClose()
      }}
      className="h-dvh max-h-none w-full max-w-none flex-col overflow-hidden bg-slate-50 p-0 shadow-2xl backdrop:bg-brand-950/60 open:flex sm:m-auto sm:h-[88dvh] sm:max-w-3xl sm:rounded-2xl"
    >
      <header className="flex items-start justify-between gap-4 border-b border-slate-200 bg-white p-4 sm:px-6">
        <div>
          <h2 id="compare-title" className="text-xl font-bold text-slate-900 sm:text-2xl">
            {title}
          </h2>
          <p className="text-slate-600">
            {part === 'hotel'
              ? 'For your whole stay'
              : part === 'outbound'
                ? `Leaving on ${shortDate(startDate)}`
                : `Back home by ${shortDate(endDate)}`}
          </p>
        </div>
        <button
          type="button"
          aria-label="Close"
          disabled={isSaving}
          onClick={onClose}
          className="flex size-11 shrink-0 items-center justify-center rounded-full text-slate-700 hover:bg-slate-100 disabled:opacity-50"
        >
          <X aria-hidden className="size-6" />
        </button>
      </header>

      <div className="relative min-h-0 flex-1 space-y-4 overflow-y-auto overscroll-contain p-4 sm:p-6">
        <p className="text-slate-600">
          {part === 'hotel'
            ? 'These hotels are real, but the prices are estimates.'
            : 'These are typical times and prices, not a live timetable.'}{' '}
          You see the real ones where you book.
          {travelers > 1 && ` Prices are for all ${travelers} of you.`}
        </p>
        {!options.data &&
          (options.error ? (
            <Problem text={options.error} onRetry={options.reload} />
          ) : (
            <Loading cards={3} />
          ))}

        <fieldset disabled={isSaving} className="min-w-0 space-y-4">
          <legend className="sr-only">Your choice</legend>
          {choices[part] === OWN && part !== 'hotel' && ownWay}
          {options.data && part === 'hotel' && (
            <HotelList hotels={options.data.hotels} onChoose={choose} />
          )}
          {options.data && part !== 'hotel' && (
            <JourneyList journeys={options.data[part]} onChoose={choose} />
          )}

          {part === 'hotel' ? (
            <section className="rounded-2xl border border-slate-200 bg-white p-5">
              <h3 className="text-lg font-semibold text-slate-900">Do you have a place to stay?</h3>
              <p className="mt-1 text-slate-600">
                For example with family, or a hotel you have booked. We plan the days without it.
              </p>
              <button
                type="button"
                disabled={choices.hotel === OWN}
                onClick={() => choose(OWN)}
                className={`${secondaryButton} mt-4`}
              >
                {choices.hotel === OWN ? 'This is in your plan' : 'We have a place to stay'}
              </button>
            </section>
          ) : (
            choices[part] !== OWN && ownWay
          )}
          {choices[part] !== null && (
            <button
              type="button"
              onClick={() => choose(null)}
              className={`${secondaryButton} w-full`}
            >
              Let TripPilot choose the best for us
            </button>
          )}
        </fieldset>
      </div>

      {(isSaving || error) && (
        <div className="border-t border-slate-200 bg-white p-4">
          {isSaving ? (
            <Notice tone="info">Changing your plan. This takes a few seconds.</Notice>
          ) : (
            <Problem text={error} />
          )}
        </div>
      )}
    </dialog>
  )
}

export default CompareDialog
