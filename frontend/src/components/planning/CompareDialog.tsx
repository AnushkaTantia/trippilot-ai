import { useState } from 'react'

import { useLoad } from '../../hooks/useLoad'
import { OWN, type ChoicePart } from '../../lib/choices'
import { pricesFrom } from '../../lib/estimates'
import { shortDate } from '../../lib/format'
import type { Choices, TripOptions, TripPlan } from '../../types/planning'
import { Loading, Notice, Problem, secondaryButton } from '../ui/basics'
import Sheet from '../ui/Sheet'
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
  // The options belong to the plan that was on the screen when this opened.
  const [loadOnce] = useState(() => load)
  const options = useLoad(loadOnce)
  const { startDate, endDate, travelers, choices } = plan.request

  const from = part === 'inbound' ? plan.destination.name : plan.origin.name
  const to = part === 'inbound' ? plan.origin.name : plan.destination.name
  const month = pricesFrom(plan)
  const since = month ? `, as of ${month}` : ''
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
    <Sheet
      title={title}
      text={
        part === 'hotel'
          ? 'For your whole stay'
          : part === 'outbound'
            ? `Leaving on ${shortDate(startDate)}`
            : `Back home by ${shortDate(endDate)}`
      }
      isBusy={isSaving}
      onClose={onClose}
      footer={
        (isSaving || error) &&
        (isSaving ? (
          <Notice tone="info">Changing your plan. This takes a few seconds.</Notice>
        ) : (
          <Problem text={error} />
        ))
      }
    >
      <p className="text-slate-600">
        {part === 'hotel'
          ? `These hotels are real. The prices are what a room like this usually costs${since}, not offers.`
          : `The trains are real, but their times come from an older timetable. Times of buses and flights are typical ones. Prices are what people usually pay${since}.`}{' '}
        You see the real ones where you book.
        {travelers > 1 && ` Prices are for ${travelers === 2 ? 'both' : `all ${travelers}`} of you.`}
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
          <HotelList
            hotels={options.data.hotels}
            hasChildren={plan.request.needs.childAges.length > 0}
            onChoose={choose}
          />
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
    </Sheet>
  )
}

export default CompareDialog
