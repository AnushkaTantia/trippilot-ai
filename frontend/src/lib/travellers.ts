import type { Berth, Gender, Meal, Seat, TravellerDetails } from '../types/travellers'
import type { ToBook, TripTraveller } from '../types/trip-details'
import { today } from './trips'

export const GENDERS: [Gender, string][] = [
  ['FEMALE', 'Female'],
  ['MALE', 'Male'],
  ['OTHER', 'Other'],
]

export const BERTHS: [Berth, string][] = [
  ['LOWER', 'Lower berth'],
  ['MIDDLE', 'Middle berth'],
  ['UPPER', 'Upper berth'],
  ['SIDE_LOWER', 'Side lower berth'],
  ['SIDE_UPPER', 'Side upper berth'],
]

export const SEATS: [Seat, string][] = [
  ['WINDOW', 'Window seat'],
  ['AISLE', 'Aisle seat'],
]

export const MEALS: [Meal, string][] = [
  ['VEGETARIAN', 'Vegetarian'],
  ['NON_VEGETARIAN', 'Non-vegetarian'],
  ['JAIN', 'Jain food'],
]

const labelOf = <T,>(list: [T, string][], value: T | null) =>
  list.find(([one]) => one === value)?.[1]

export const genderOf = (gender: Gender) => labelOf(GENDERS, gender) ?? ''

/** The age in full years on a day like "2027-02-10" */
export function ageOn(birthDate: string, day: string): number {
  const years = Number(day.slice(0, 4)) - Number(birthDate.slice(0, 4))
  return day.slice(5, 10) < birthDate.slice(5, 10) ? years - 1 : years
}

export const inYears = (age: number) =>
  age < 1 ? 'under 1 year' : age === 1 ? '1 year' : `${age} years`

/** "2 February 1960" */
export function longDate(value: string): string {
  const [year, month, day] = value.split('-').map(Number)
  return new Intl.DateTimeFormat('en-IN', { dateStyle: 'long' }).format(new Date(year, month - 1, day))
}

type Wishes = Pick<TravellerDetails, 'berth' | 'seat' | 'meal'>

/** "Lower berth, Jain food", or nothing */
export const wishesOf = ({ berth, seat, meal }: Wishes) =>
  [labelOf(BERTHS, berth), labelOf(SEATS, seat), labelOf(MEALS, meal)].filter(Boolean).join(', ')

/** Trains have berths, buses and planes have seats, and a hotel asks for none of this. */
export function wishesFor(type: ToBook['type'], { berth, seat, meal }: Wishes): string {
  return wishesOf({
    berth: type === 'TRAIN' ? berth : null,
    seat: type === 'BUS' || type === 'FLIGHT' ? seat : null,
    meal: type === 'TRAIN' || type === 'FLIGHT' ? meal : null,
  })
}

/** Women from 45 and men from 60 can ask the railway for a lower berth. */
export const getsLowerBerth = ({ age, gender }: Pick<TripTraveller, 'age' | 'gender'>) =>
  age >= (gender === 'FEMALE' ? 45 : 60)

export const MONTHS = Array.from({ length: 12 }, (_, month) =>
  new Intl.DateTimeFormat('en-IN', { month: 'long' }).format(new Date(2000, month, 1)),
)

/** Null if there is no such day, or if it is still to come. */
export function toBirthDate(day: number, month: number, year: number): string | null {
  const date = new Date(year, month - 1, day)
  const isReal = date.getFullYear() === year && date.getMonth() === month - 1 && date.getDate() === day
  const text = [year, month, day].map((part) => String(part).padStart(2, '0')).join('-')
  return isReal && year > 1900 && text <= today() ? text : null
}
