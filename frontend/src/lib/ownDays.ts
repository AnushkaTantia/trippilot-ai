import type { DayPlan, DayStop, PlanItem, TripPlan } from '../types/planning'

const LONGEST_TITLE = 100

const toStop = (item: PlanItem): DayStop => ({
  kind: item.type === 'VISIT' ? 'VISIT' : item.place ? 'DINNER' : 'LUNCH',
  placeId: item.place?.id ?? null,
  title: item.title.slice(0, LONGEST_TITLE),
  start: null,
  minutes: null,
})

/** Every day of the plan as something that can be changed. */
export function daysOf(plan: TripPlan): DayPlan[] {
  const own = plan.request.choices.days
  return plan.days.map(({ date, items }) => ({
    date,
    stops:
      own.length > 0
        ? (own.find((day) => day.date === date)?.stops ?? [])
        : items.filter(({ type }) => type === 'VISIT' || type === 'MEAL').map(toStop),
  }))
}

/** Where a stop is in the plan. It is missing there if it does not fit any more. */
export function itemOfStop(plan: TripPlan, date: string, stop: DayStop): PlanItem | undefined {
  const items = plan.days.find((day) => day.date === date)?.items ?? []
  return items.find(({ type, place, title }) => {
    if (stop.kind === 'VISIT') return type === 'VISIT' && place?.id === stop.placeId
    if (stop.kind === 'EVENT') return type === 'EVENT' && title === stop.title
    return type === 'MEAL' && (place?.id ?? null) === stop.placeId
  })
}

/** Sights come before dinner, and lunch comes in the middle of them. */
export function withStop(stops: DayStop[], added: DayStop): DayStop[] {
  const dinner = stops.findIndex(({ kind }) => kind === 'DINNER')
  const end = added.kind === 'DINNER' || dinner < 0 ? stops.length : dinner
  return stops.toSpliced(added.kind === 'LUNCH' ? Math.ceil(end / 2) : end, 0, added)
}

export const withoutStop = (stops: DayStop[], index: number) => stops.toSpliced(index, 1)

export function moved(stops: DayStop[], index: number, by: -1 | 1): DayStop[] {
  return stops.toSpliced(index, 1).toSpliced(index + by, 0, stops[index])
}

/** Who sets a time expects the stop between the ones before and after it. */
export function inOrderOfTime(
  stops: DayStop[],
  index: number,
  timeOf: (stop: DayStop) => string | null,
): DayStop[] {
  const stop = stops[index]
  const others = stops.toSpliced(index, 1)
  if (!stop.start) return stops
  const { start } = stop
  const next = others.findIndex((other) => (timeOf(other) ?? '') > start)
  return others.toSpliced(next < 0 ? others.length : next, 0, stop)
}
