import { ArrowDown, ArrowUp, Plus, Trash2 } from 'lucide-react'
import { useRef, useState } from 'react'

import type { PlanChange } from '../../hooks/usePlanChange'
import type { ChoiceActions } from '../../lib/choices'
import { duration, shortDate, time } from '../../lib/format'
import { daysOf, inOrderOfTime, itemOfStop, moved, withoutStop, withStop } from '../../lib/ownDays'
import type { DayPlan, DayStop, StopKind, TripPlan } from '../../types/planning'
import { TypeIcon } from '../trip/icons'
import { inputClass, labelClass, Notice, primaryButton, Problem, secondaryButton } from '../ui/basics'
import Sheet from '../ui/Sheet'
import AddStop from './AddStop'

const ICONS: Record<StopKind, string> = {
  VISIT: 'VISIT',
  LUNCH: 'MEAL',
  DINNER: 'MEAL',
  EVENT: 'EVENT',
}

const LENGTHS = [30, 45, 60, 90, 120, 180, 240, 300, 360, 480]
const MOST_STOPS = 15

const iconButton =
  'flex size-11 items-center justify-center rounded-full text-slate-700 transition hover:bg-slate-100 disabled:opacity-30'

interface EditDayProps {
  plan: TripPlan
  date: string
  loadPlaces: ChoiceActions['loadPlaces']
  change: PlanChange
  onClose: () => void
}

/** Changes what happens on one day. The server works out the times when it is saved. */
function EditDay({ plan, date, loadPlaces, change, onClose }: EditDayProps) {
  // Every day, because a stop can move to another one.
  const [original] = useState(() => daysOf(plan))
  const [days, setDraft] = useState(original)
  const [isAdding, setIsAdding] = useState(false)
  const [news, setNews] = useState('')
  const hasNewTime = useRef(false)
  const isChanged = days !== original
  const number = plan.days.findIndex((day) => day.date === date) + 1
  const stops = days.find((day) => day.date === date)?.stops ?? []

  function setDays(changed: DayPlan[]) {
    // What the server said was about the day before this change.
    change.clearError()
    setDraft(changed)
  }

  const setStops = (changed: DayStop[]) =>
    setDays(days.map((day) => (day.date === date ? { ...day, stops: changed } : day)))

  const update = (index: number, part: Partial<DayStop>) =>
    setStops(stops.with(index, { ...stops[index], ...part }))

  const startOf = (stop: DayStop) => {
    const planned = itemOfStop(plan, date, stop)
    return stop.start?.slice(0, 5) ?? (planned ? time(planned.start) : null)
  }

  function remove(index: number) {
    setNews(`${stops[index].title} is taken out.`)
    setStops(withoutStop(stops, index))
  }

  function moveToDay(index: number, target: string) {
    const stop = { ...stops[index], start: null }
    setNews(`${stop.title} is now on ${shortDate(target)}.`)
    setDays(
      days.map((day) => {
        if (day.date === date) return { ...day, stops: withoutStop(day.stops, index) }
        return day.date === target ? { ...day, stops: withStop(day.stops, stop) } : day
      }),
    )
  }

  /** Not while somebody types, because "17:00" starts with a 1. */
  function sortByNewTime(index: number) {
    if (hasNewTime.current) setStops(inOrderOfTime(stops, index, startOf))
    hasNewTime.current = false
  }

  function add(stop: DayStop) {
    const added = withStop(stops, stop)
    setNews(`${stop.title} is added.`)
    setStops(stop.start ? inOrderOfTime(added, added.indexOf(stop), startOf) : added)
    setIsAdding(false)
  }

  function describe(stop: DayStop): string {
    const item = itemOfStop(plan, date, stop)
    if (!isChanged && !item) return 'Does not fit into this day now'
    if (!isChanged && item) {
      return item.end ? `${time(item.start)} to ${time(item.end)}` : time(item.start)
    }
    const length = stop.minutes ? `, for ${duration(stop.minutes)}` : ''
    return (stop.start ? `At ${stop.start.slice(0, 5)}` : 'We work out the time') + length
  }

  return (
    <Sheet
      title={`Change day ${number}`}
      text={shortDate(date)}
      isBusy={change.isBusy}
      isEasyToClose={!isChanged}
      onClose={onClose}
      footer={
        <div className="space-y-3">
          {!change.isBusy && <Problem text={change.error} />}
          <div className="flex gap-3 sm:justify-end">
            <button
              type="button"
              disabled={change.isBusy}
              onClick={onClose}
              className={`${secondaryButton} flex-1 sm:flex-none`}
            >
              Cancel
            </button>
            <button
              type="button"
              disabled={change.isBusy || !isChanged}
              onClick={() => change.save({ ...plan.request.choices, days }, onClose)}
              className={`${primaryButton} flex-1 sm:flex-none`}
            >
              {change.isBusy ? 'Saving...' : 'Save this day'}
            </button>
          </div>
        </div>
      }
    >
      <p className="text-slate-600">
        Put things in the order you like. When you save, we work out the times and the cabs for you.
      </p>
      <p aria-live="polite" className="sr-only">
        {news}
      </p>

      <fieldset disabled={change.isBusy} className="min-w-0 space-y-4">
        <legend className="sr-only">What you do on this day</legend>
        {stops.length === 0 && (
          <Notice tone="info">This day is free. Add something, or keep it for a rest.</Notice>
        )}
        <ol className="space-y-3">
          {stops.map((stop, index) => (
            <li
              // The same thing can be there twice, but then its place in the list is different.
              key={`${stop.kind}-${stop.placeId ?? stop.title}-${stops.slice(0, index).filter((other) => other.kind === stop.kind && other.placeId === stop.placeId && other.title === stop.title).length}`}
              className="rounded-2xl border border-slate-200 bg-white p-4"
            >
              <div className="flex flex-wrap items-center gap-x-3 gap-y-1">
                <TypeIcon type={ICONS[stop.kind]} />
                <div className="min-w-0 flex-1 basis-40">
                  <p className="text-lg font-semibold leading-snug text-slate-900">{stop.title}</p>
                  <p className="tabular-nums text-slate-600">{describe(stop)}</p>
                </div>
                <div className="ml-auto flex">
                  <button
                    type="button"
                    aria-label={`Move ${stop.title} up`}
                    disabled={index === 0}
                    onClick={() => setStops(moved(stops, index, -1))}
                    className={iconButton}
                  >
                    <ArrowUp aria-hidden className="size-5" />
                  </button>
                  <button
                    type="button"
                    aria-label={`Move ${stop.title} down`}
                    disabled={index === stops.length - 1}
                    onClick={() => setStops(moved(stops, index, 1))}
                    className={iconButton}
                  >
                    <ArrowDown aria-hidden className="size-5" />
                  </button>
                  <button
                    type="button"
                    aria-label={`Take out ${stop.title}`}
                    onClick={() => remove(index)}
                    className={`${iconButton} hover:text-red-700`}
                  >
                    <Trash2 aria-hidden className="size-5" />
                  </button>
                </div>
              </div>
              <details className="mt-2">
                <summary className="cursor-pointer py-1.5 font-medium text-brand-700">
                  Time, length or another day
                </summary>
                <div className="mt-2 grid gap-4 sm:grid-cols-3">
                  <label className={labelClass}>
                    Start
                    <input
                      type="time"
                      value={stop.start?.slice(0, 5) ?? ''}
                      onChange={(event) => {
                        hasNewTime.current = true
                        update(index, { start: event.target.value || null })
                      }}
                      onBlur={() => sortByNewTime(index)}
                      className={`${inputClass} mt-1.5`}
                    />
                    <span className="mt-1 block text-sm font-normal text-slate-600">
                      Empty: we find the best time
                    </span>
                  </label>
                  <label className={labelClass}>
                    How long
                    <select
                      value={stop.minutes ?? ''}
                      onChange={(event) =>
                        update(index, { minutes: event.target.value ? Number(event.target.value) : null })
                      }
                      className={`${inputClass} mt-1.5`}
                    >
                      <option value="">As usual</option>
                      {/* Somebody can have chosen a length that is not in this list, for example in the chat. */}
                      {[...new Set([...LENGTHS, ...(stop.minutes ? [stop.minutes] : [])])]
                        .sort((a, b) => a - b)
                        .map((minutes) => (
                          <option key={minutes} value={minutes}>
                            {duration(minutes)}
                          </option>
                        ))}
                    </select>
                  </label>
                  <label className={labelClass}>
                    Day
                    <select
                      value={date}
                      onChange={(event) => moveToDay(index, event.target.value)}
                      className={`${inputClass} mt-1.5`}
                    >
                      {plan.days.map((day) => (
                        <option
                          key={day.date}
                          value={day.date}
                          disabled={
                            day.date !== date &&
                            (days.find((other) => other.date === day.date)?.stops.length ?? 0) >= MOST_STOPS
                          }
                        >
                          Day {day.number}, {shortDate(day.date)}
                        </option>
                      ))}
                    </select>
                  </label>
                </div>
              </details>
            </li>
          ))}
        </ol>

        {isAdding ? (
          <AddStop
            date={date}
            days={days}
            load={loadPlaces}
            onAdd={add}
            onClose={() => setIsAdding(false)}
          />
        ) : (
          <button
            type="button"
            disabled={stops.length >= MOST_STOPS}
            onClick={() => setIsAdding(true)}
            className={`${secondaryButton} w-full`}
          >
            <Plus aria-hidden className="size-5" />
            Add something
          </button>
        )}
      </fieldset>
    </Sheet>
  )
}

export default EditDay
