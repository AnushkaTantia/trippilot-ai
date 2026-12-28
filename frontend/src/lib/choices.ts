import type {
  Choices,
  PlanItem,
  PlanRequest,
  TripOptions,
  TripPlaces,
  TripPlan,
} from '../types/planning'

/** A ticket, a car or a bed that people have already */
export const OWN = 'OWN'

export const NO_CHOICES: Choices = {
  outbound: null,
  inbound: null,
  hotel: null,
  arriveAt: null,
  leaveAt: null,
  skip: [],
  days: [],
}

/** The parts of a plan that people can compare */
export type ChoicePart = 'outbound' | 'inbound' | 'hotel'

/** Where a plan gets its options from, and where a choice goes to */
export interface ChoiceActions {
  load: () => Promise<TripOptions>
  loadPlaces: () => Promise<TripPlaces>
  /** Gives back the changed plan. */
  save: (choices: Choices) => Promise<TripPlan>
}

/** The first long ride goes there, the last one goes home. */
export function itemOf(plan: TripPlan, part: ChoicePart): PlanItem | undefined {
  const items = plan.days.flatMap((day) => day.items)
  if (part === 'hotel') return items.find(({ type }) => type === 'STAY')
  const rides = items.filter(({ type }) => type === 'TRAVEL')
  return part === 'outbound' ? rides[0] : rides.at(-1)
}

/** Someone who drives needs no ticket and no cabs. */
export const hasOwnCar = ({ outbound, inbound, skip }: Choices) =>
  outbound === OWN && inbound === OWN && skip.includes('CABS')

export function withOwnCar(choices: Choices, isOwn: boolean): Choices {
  return {
    ...choices,
    outbound: isOwn ? OWN : null,
    inbound: isOwn ? OWN : null,
    arriveAt: null,
    leaveAt: null,
    skip: [...choices.skip.filter((part) => part !== 'CABS'), ...(isOwn ? (['CABS'] as const) : [])],
  }
}

const ifOwn = (choice: string | null) => (choice === OWN ? OWN : null)

/** A train of one day is no answer for another day. What still fits the changed trip stays. */
export function keepFitting(old: PlanRequest, changed: PlanRequest): PlanRequest {
  const isSame = (...keys: (keyof PlanRequest)[]) =>
    keys.every((key) => JSON.stringify(old[key]) === JSON.stringify(changed[key]))
  // The form was filled in before the last choice, so it does not know about it.
  const { choices } = old
  if (!isSame('destination')) {
    return { ...changed, choices: { ...NO_CHOICES, skip: choices.skip } }
  }
  const hasSameJourney = isSame('origin', 'startDate', 'endDate', 'transport', 'comfort')
  return {
    ...changed,
    choices: {
      ...choices,
      ...(!hasSameJourney && {
        outbound: ifOwn(choices.outbound),
        inbound: ifOwn(choices.inbound),
      }),
      ...(!isSame('startDate', 'endDate') && { arriveAt: null, leaveAt: null }),
      // Whoever asks for other days wants new ones.
      ...(!isSame('startDate', 'endDate', 'pace', 'interests', 'needs') && { days: [] }),
      ...(!isSame('comfort') && { hotel: ifOwn(choices.hotel) }),
    },
  }
}
