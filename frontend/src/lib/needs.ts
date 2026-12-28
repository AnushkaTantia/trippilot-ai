import type { Preferences } from '../types/trip-details'
import type { Comfort, Food, Needs, Pace, PlanRequest, Transport, Walking } from '../types/planning'
import { people } from './format'

export const MAX_TRAVELLERS = 12

/** The age of a child until somebody chooses it */
export const NO_AGE = -1

export const NO_NEEDS: Needs = {
  childAges: [],
  seniors: 0,
  walking: 'NORMAL',
  food: [],
  foodNote: null,
}

export const WALKING: [Exclude<Walking, 'NORMAL'>, string][] = [
  ['LITTLE', 'Little walking'],
  ['WHEELCHAIR', 'Wheelchair'],
]

export const FOOD: [Food, string][] = [
  ['VEGETARIAN', 'Vegetarian'],
  ['JAIN', 'Jain food'],
  ['VEGAN', 'Vegan'],
  ['HALAL', 'Halal'],
]

/** "2 adults, 2 children (4, 9)" */
export function party(travelers: number, childAges: number[]): string {
  const children = childAges.length
  if (children === 0) return people(travelers)
  const adults = travelers - children
  const ages = childAges.includes(NO_AGE)
    ? ''
    : ` (${childAges.map((age) => (age === 0 ? 'baby' : age)).join(', ')})`
  return `${adults} ${adults === 1 ? 'adult' : 'adults'}, ${children} ${children === 1 ? 'child' : 'children'}${ages}`
}

/** "1 person over 60, little walking, Jain food", or nothing */
export function needsText({ seniors, walking, food, foodNote }: Needs): string {
  const chosen = [
    seniors > 0 && `${people(seniors)} over 60`,
    WALKING.find(([name]) => name === walking)?.[1].toLowerCase(),
    ...FOOD.filter(([name]) => food.includes(name)).map(([, label]) =>
      label === 'Jain food' ? label : `${label.toLowerCase()} food`,
    ),
    foodNote,
  ]
  return chosen.filter(Boolean).join(', ')
}

/** Preferences are lists of words, so that the AI planner can read them too. */
export function readNeeds({ dietary, accessibility }: Preferences): Pick<Needs, 'walking' | 'food' | 'foodNote'> {
  const access = accessibility.join(' ')
  const isFood = (text: string, food: Food) =>
    new RegExp(`^(pure )?${food === 'VEGETARIAN' ? 'veg(etarian)?' : food}( food)?$`, 'i').test(text.trim())
  const other = dietary.filter((text) => !FOOD.some(([food]) => isFood(text, food)))
  return {
    walking: /wheel ?chair|step.?free/i.test(access)
      ? 'WHEELCHAIR'
      : /walk|steps|stairs/i.test(access)
        ? 'LITTLE'
        : 'NORMAL',
    food: FOOD.map(([food]) => food).filter((food) => dietary.some((text) => isFood(text, food))),
    foodNote: other.join(', ') || null,
  }
}

export function writeNeeds({ walking, food, foodNote }: Pick<Needs, 'walking' | 'food' | 'foodNote'>) {
  return {
    dietary: [
      ...FOOD.filter(([name]) => food.includes(name)).map(([, label]) => label),
      ...(foodNote?.trim() ? [foodNote.trim()] : []),
    ],
    accessibility: WALKING.filter(([name]) => name === walking).map(([, label]) => label),
  }
}

/** People write "slow and relaxed" as well as "Relaxed". */
export function readPace(style: string | null): Pace {
  if (/slow|relax|calm|easy/i.test(style ?? '')) return 'RELAXED'
  return /much|busy|pack|fast/i.test(style ?? '') ? 'PACKED' : 'MODERATE'
}

/** Fills in what somebody saved, so that nobody has to answer the same questions for every trip. */
export function withPreferences(request: PlanRequest, saved: Preferences): PlanRequest {
  return {
    ...request,
    transport: (saved.preferredTransport as Transport | null) ?? request.transport,
    comfort: (saved.preferredBudgetLevel as Comfort | null) ?? request.comfort,
    pace: readPace(saved.travelStyle),
    needs: { ...request.needs, ...readNeeds(saved) },
  }
}
