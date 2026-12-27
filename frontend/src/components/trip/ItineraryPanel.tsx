import { Pencil, Route, ThumbsDown, ThumbsUp } from 'lucide-react'
import { useCallback, useMemo } from 'react'
import { Link, useNavigate } from 'react-router-dom'

import { useAuth } from '../../context/AuthContext'
import { useAction } from '../../hooks/useAction'
import { useLoad } from '../../hooks/useLoad'
import { changeTrip } from '../../services/planningService'
import { getItinerary, getVotes, vote } from '../../services/tripDetailsService'
import type { Votes as VoteSummary } from '../../types/trip-details'
import { EmptyState, Loading, primaryButton, Problem, secondaryButton } from '../ui/basics'
import DayCard from './DayCard'
import TripMap from './TripMap'

interface VotesProps {
  title: string
  votes: VoteSummary | undefined
  onVote: (value: number) => void
}

function Votes({ title, votes, onVote }: VotesProps) {
  return (
    <div className="mt-2 flex gap-2">
      {([
        [1, ThumbsUp, 'Like', votes?.up],
        [-1, ThumbsDown, 'Dislike', votes?.down],
      ] as const).map(([value, Icon, name, total]) => (
        <button
          key={value}
          type="button"
          aria-label={`${name} ${title}, ${total ?? 0} so far`}
          aria-pressed={votes?.mine === value}
          onClick={() => onVote(value)}
          className={`flex min-h-9 items-center gap-1.5 rounded-full border px-3 text-sm ${
            votes?.mine === value
              ? 'border-brand-700 bg-brand-50 font-semibold text-brand-800'
              : 'border-slate-300 text-slate-700 hover:border-brand-600'
          }`}
        >
          <Icon aria-hidden className="size-4" />
          {total ?? 0}
        </button>
      ))}
    </div>
  )
}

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

  if (!data) return error ? <Problem text={error} onRetry={reload} /> : <Loading cards={3} />

  if (!data.itinerary) {
    return (
      <EmptyState
        icon={Route}
        title="No day-by-day plan yet"
        text="TripPilot can plan a trip for you, with times, places and costs for every day."
      >
        <Link to="/plan" className={primaryButton}>
          Plan a trip
        </Link>
      </EmptyState>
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
          <Pencil aria-hidden className="size-4.5" />
          Change this plan
        </button>
      </div>
      <Problem text={action.error ?? error} />
      <TripMap points={points} />

      {data.itinerary.days.map((day) => (
        <DayCard
          key={day.id}
          number={day.dayNumber}
          title={day.title}
          date={day.itineraryDate}
          entries={[...day.items]
            .sort((a, b) => (a.startTime ?? '').localeCompare(b.startTime ?? ''))
            .map((item) => ({
              key: item.id,
              start: item.startTime,
              type: item.itemType,
              title: item.title,
              note: item.description,
              cost: item.estimatedCost,
              extra: (item.itemType === 'VISIT' || item.itemType === 'MEAL') && (
                <Votes
                  title={item.title}
                  votes={votes.get(item.id)}
                  onVote={(value) => castVote(item.id, value)}
                />
              ),
            }))}
        />
      ))}

      <p className="text-sm text-slate-600">
        All times and prices are estimates, not live offers. You see the real ones on the
        website where you book.
      </p>
    </div>
  )
}

export default ItineraryPanel
