import type { Sight } from '../types/destination'

export interface StopPlace {
  name: string
  latitude: number
  longitude: number
}

/** One line of a day: a ride, a hotel, a sight or a meal. */
export interface Stop {
  key: string
  start: string | null
  type: string
  title: string
  note: string | null
  cost: number | null
  place: StopPlace | null
  /** Left out because of a delay. It stays in the plan, so that people see what they miss. */
  isSkipped?: boolean
}

/** A day of a new plan or of a saved trip. Both are shown the same way. */
export interface TripDay {
  number: number
  date: string
  title: string | null
  weather: string | null
  stops: Stop[]
}

export interface MapPoint extends StopPlace {
  key: string
  type: string
  /** The number on the map. The hotel has a picture of a bed instead. */
  number: number | null
}

/** A plan calls every long ride TRAVEL. Its title says which kind it is. */
export function kindOf({ type, title }: { type: string; title: string }): string {
  if (type !== 'TRAVEL') return type
  if (/flight/i.test(title)) return 'FLIGHT'
  if (/\bbus\b/i.test(title)) return 'BUS'
  return /train/i.test(title) ? 'TRAIN' : type
}

export const isVisit = (stop: Stop) => stop.type === 'VISIT' && !stop.isSkipped

/** The places somebody goes to on one day, numbered from morning to night. */
export function numberStops(day: TripDay): Map<string, number> {
  const stops = day.stops.filter((stop) => stop.place && (isVisit(stop) || stop.type === 'MEAL'))
  return new Map(stops.map((stop, index) => [stop.key, index + 1]))
}

function toPoint(stop: Stop, number: number | null): MapPoint[] {
  return stop.place ? [{ ...stop.place, key: stop.key, type: stop.type, number }] : []
}

export interface MapView {
  points: MapPoint[]
  /** The numbers are days, not the order within one day. */
  isWholeTrip: boolean
}

/** What the map shows for a day, or for the whole trip if there is nothing to see that day. */
export function mapViewOf(days: TripDay[], day: TripDay | null): MapView {
  const hotel = days
    .flatMap(({ stops }) => stops)
    .filter(({ type }) => type === 'STAY')
    .flatMap((stop) => toPoint(stop, null))
    .slice(0, 1)

  const numbers = day ? numberStops(day) : new Map<string, number>()
  if (day && numbers.size > 0) {
    const stops = day.stops.filter(({ key }) => numbers.has(key))
    return {
      points: [...hotel, ...stops.flatMap((stop) => toPoint(stop, numbers.get(stop.key) ?? null))],
      isWholeTrip: false,
    }
  }
  const visits = days.flatMap(({ number, stops }) =>
    stops.filter(isVisit).flatMap((stop) => toPoint(stop, number)),
  )
  return { points: [...hotel, ...visits], isWholeTrip: true }
}

/** The same sight has the same id on every day, so that its photo is looked up once. */
export const sightId = ({ name, latitude, longitude }: StopPlace) =>
  `${name}@${latitude},${longitude}`

export function sightsOf(days: TripDay[]): Sight[] {
  const places = days
    .flatMap(({ stops }) => stops)
    .filter(isVisit)
    .flatMap(({ place }) => (place ? [place] : []))
  return [...new Map(places.map((place) => [sightId(place), toSight(place)])).values()]
}

const toSight = ({ name, latitude, longitude }: StopPlace): Sight => ({
  id: sightId({ name, latitude, longitude }),
  name,
  latitude,
  longitude,
})

/** Opens the way there in the maps app of the phone, or on the website of Google Maps. */
export const directionsTo = ({ latitude, longitude }: StopPlace) =>
  `https://www.google.com/maps/dir/?api=1&destination=${latitude},${longitude}`
