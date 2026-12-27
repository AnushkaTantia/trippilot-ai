import { useCallback, useMemo } from 'react'
import { Link, useNavigate } from 'react-router-dom'

import { useAuth } from '../../context/AuthContext'
import { useAction } from '../../hooks/useAction'
import { useLoad } from '../../hooks/useLoad'
import { money, shortDate, time } from '../../lib/format'
import { changeTrip } from '../../services/planningService'
import { getItinerary, getVotes, vote } from '../../services/tripDetailsService'
import { Card, Hint, Problem, secondaryButton } from '../ui/basics'
import { iconFor } from './icons'
import TripMap from './TripMap'

function ItineraryPanel({ tripId }: { tripId: number }) {
  const token = useAuth().token ?? ''
  const navigate = useNavigate()
  const action = useAction()

  const load = useCallback(async () => {
    const [itinerary, votes] = await Promise.all([
      getItinerary(tripId, token),
      getVotes(tripId, token),
    ])
    return { itinerary, votes }
  }, [tripId, token])
  const { data, error, reload } = useLoad(load)

  const points = useMemo(
    () =>
      (data?.itinerary?.days ?? [])
        .flatMap((day) => day.items)
        .filter((item) => item.itemType === 'VISIT' || item.itemType === 'STAY')
        .flatMap((item) =>
          item.latitude != null && item.longitude != null
            ? [{
                name: item.locationName ?? item.title,
                type: item.itemType,
                latitude: item.latitude,
                longitude: item.longitude,
              }]
            : [],
        ),
    [data],
  )

  if (!data) return <Hint>{error ?? 'Loading your plan...'}</Hint>

  if (!data.itinerary) {
    return (
      <Card>
        <Hint>
          This trip has no day-by-day plan yet.{' '}
          <Link to="/plan" className="font-semibold text-sky-700">
            Let TripPilot plan one
          </Link>
        </Hint>
      </Card>
    )
  }

  const votes = new Map(data.votes.map((entry) => [entry.itemId, entry]))

  function castVote(itemId: number, value: number) {
    const current = votes.get(itemId)?.mine ?? 0
    void action.run(async () => {
      await vote(tripId, itemId, current === value ? 0 : value, token)
      reload()
    })
  }

  function change() {
    void action.run(async () => {
      const session = await changeTrip(tripId, token)
      navigate(`/plan/${session.id}`)
    })
  }

  return (
    <div className="space-y-5">
      <div className="flex justify-end">
        <button
          type="button"
          className={secondaryButton}
          disabled={action.isBusy}
          onClick={change}
        >
          Change this plan
        </button>
      </div>
      <Problem text={action.error ?? error} />
      <TripMap points={points} />

      {data.itinerary.days.map((day) => (
        <Card key={day.id}>
          <div className="flex flex-wrap items-baseline justify-between gap-2">
            <h3 className="font-semibold text-slate-900">
              Day {day.dayNumber}
              {day.title && `: ${day.title}`}
            </h3>
            <p className="text-sm text-slate-500">{shortDate(day.itineraryDate)}</p>
          </div>
          {day.items.length === 0 && (
            <p className="mt-3 text-sm text-slate-500">On the way.</p>
          )}
          <ol className="mt-4 space-y-4">
            {[...day.items]
              .sort((a, b) => (a.startTime ?? '').localeCompare(b.startTime ?? ''))
              .map((item) => {
                const count = votes.get(item.id)
                return (
                  <li key={item.id} className="flex gap-3 text-sm">
                    <span className="w-11 shrink-0 pt-0.5 font-medium tabular-nums text-slate-500">
                      {item.startTime && time(item.startTime)}
                    </span>
                    <span aria-hidden>{iconFor(item.itemType)}</span>
                    <div className="min-w-0 flex-1">
                      <p className="font-medium text-slate-900">{item.title}</p>
                      {item.description && (
                        <p className="text-slate-500">{item.description}</p>
                      )}
                      {(item.itemType === 'VISIT' || item.itemType === 'MEAL') && (
                        <div className="mt-1.5 flex gap-2">
                          {([[1, '👍', 'Like', count?.up], [-1, '👎', 'Dislike', count?.down]] as const).map(
                            ([value, icon, name, total]) => (
                              <button
                                key={value}
                                type="button"
                                aria-label={`${name} ${item.title}`}
                                aria-pressed={count?.mine === value}
                                onClick={() => castVote(item.id, value)}
                                className={`rounded-full border px-2.5 py-0.5 text-xs ${
                                  count?.mine === value
                                    ? 'border-sky-500 bg-sky-50'
                                    : 'border-slate-200 hover:bg-slate-50'
                                }`}
                              >
                                {icon} {total ?? 0}
                              </button>
                            ),
                          )}
                        </div>
                      )}
                    </div>
                    {item.estimatedCost != null && item.estimatedCost > 0 && (
                      <span className="shrink-0 text-right text-slate-700">
                        {money(item.estimatedCost)}
                      </span>
                    )}
                  </li>
                )
              })}
          </ol>
        </Card>
      ))}

      <p className="text-xs text-slate-500">
        All times and prices are estimates, not live offers. You see the real ones on the
        website where you book.
      </p>
    </div>
  )
}

export default ItineraryPanel
