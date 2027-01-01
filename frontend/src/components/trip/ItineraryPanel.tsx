import { Pencil, Route, ThumbsDown, ThumbsUp } from 'lucide-react'
import { useCallback } from 'react'
import { Link, useNavigate } from 'react-router-dom'

import { useAuth } from '../../context/AuthContext'
import { useAction } from '../../hooks/useAction'
import { useLoad } from '../../hooks/useLoad'
import { changeTrip } from '../../services/planningService'
import { getItinerary, getVotes, vote } from '../../services/tripDetailsService'
import type { Trip } from '../../types/trip'
import type { ItineraryDay, Votes as VoteSummary } from '../../types/trip-details'
import type { TripDay } from '../../lib/tripDays'
import {
  accentButton,
  EmptyState,
  Loading,
  primaryButton,
  Problem,
  secondaryButton,
} from '../ui/basics'
import PriceCard from './PriceCard'
import TripDays from './TripDays'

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

const COST_LABELS: Record<string, string> = {
  TRAVEL: 'Getting there and back',
  STAY: 'Hotel',
  CAB: 'Cabs',
  MEAL: 'Food',
  VISIT: 'Entry fees',
}

function toTripDay(day: ItineraryDay): TripDay {
  return {
    number: day.dayNumber,
    date: day.itineraryDate,
    title: day.title,
    weather: null,
    stops: [...day.items]
      .sort((a, b) => (a.startTime ?? '').localeCompare(b.startTime ?? ''))
      .map((item) => {
        const isSkipped = item.description?.startsWith('Skipped') ?? false
        return {
          key: String(item.id),
          start: item.startTime,
          type: item.itemType,
          title: item.title,
          note: item.description,
          cost: isSkipped ? null : item.estimatedCost,
          isSkipped,
          place:
            item.latitude != null && item.longitude != null
              ? {
                  name: item.locationName ?? item.title,
                  latitude: item.latitude,
                  longitude: item.longitude,
                }
              : null,
        }
      }),
  }
}

/** What each kind of thing costs, in the order of the labels */
function costsOf(days: TripDay[]): [string, number][] {
  const sums = new Map(Object.values(COST_LABELS).map((label) => [label, 0]))
  for (const { type, cost } of days.flatMap(({ stops }) => stops)) {
    const label = COST_LABELS[type] ?? 'Other'
    sums.set(label, (sums.get(label) ?? 0) + (cost ?? 0))
  }
  return [...sums]
}

interface ItineraryPanelProps {
  trip: Trip
  canEdit: boolean
  onBook: () => void
}

function ItineraryPanel({ trip, canEdit, onBook }: ItineraryPanelProps) {
  const tripId = trip.id
  const token = useAuth().token ?? ''
  const navigate = useNavigate()
  const action = useAction()

  const loadItinerary = useCallback(async () => {
    const itinerary = await getItinerary(tripId, token)
    return { days: itinerary?.days.map(toTripDay) ?? null, taxes: itinerary?.taxes ?? null }
  }, [tripId, token])
  const loadVotes = useCallback(() => getVotes(tripId, token), [tripId, token])
  const { data, error, reload } = useLoad(loadItinerary)
  // Apart from the days, so that a vote does not move the map.
  const votes = useLoad(loadVotes)

  if (!data) return error ? <Problem text={error} onRetry={reload} /> : <Loading cards={3} />

  if (!data.days) {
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

  const voteOf = (itemId: number) => votes.data?.find((entry) => entry.itemId === itemId)

  function castVote(itemId: number, value: number) {
    const current = voteOf(itemId)?.mine ?? 0
    void action.run(async () => {
      await vote(tripId, itemId, current === value ? 0 : value, token)
      votes.reload()
    })
  }

  function change() {
    void action.run(async () => {
      const session = await changeTrip(tripId, token)
      navigate(`/plan/${session.id}`)
    })
  }

  const costs = costsOf(data.days)
  const total = costs.reduce((sum, [, amount]) => sum + amount, 0)
  const book = (
    <button type="button" onClick={onBook} className={accentButton}>
      What to book
    </button>
  )

  return (
    <div className="space-y-5">
      <Problem text={action.error ?? votes.error} />
      <TripDays
        town={trip.destination}
        days={data.days}
        total={total}
        action={book}
        price={
          <PriceCard
            total={total}
            travelers={trip.travelerCount}
            taxes={data.taxes}
            costs={costs}
            action={
              <>
                {book}
                {canEdit && (
                  <button
                    type="button"
                    className={secondaryButton}
                    disabled={action.isBusy}
                    onClick={change}
                  >
                    <Pencil aria-hidden className="size-4.5" />
                    Change this plan
                  </button>
                )}
              </>
            }
          />
        }
        renderExtra={({ key, type, title, isSkipped }) =>
          !isSkipped &&
          (type === 'VISIT' || type === 'MEAL') && (
            <Votes
              title={title}
              votes={voteOf(Number(key))}
              onVote={(value) => castVote(Number(key), value)}
            />
          )
        }
      />
      <p className="text-sm text-slate-600">
        All times and prices are estimates, not live offers. You see the real ones on the
        website where you book.
      </p>
    </div>
  )
}

export default ItineraryPanel
