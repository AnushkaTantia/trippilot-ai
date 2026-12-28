export type Transport = 'ANY' | 'TRAIN' | 'FLIGHT' | 'ROAD'
export type Comfort = 'BUDGET' | 'STANDARD' | 'PREMIUM'
export type Pace = 'RELAXED' | 'MODERATE' | 'PACKED'
export type Interest =
  | 'SIGHTS' | 'NATURE' | 'BEACHES' | 'TEMPLES' | 'HISTORY' | 'FUN'

export type Walking = 'NORMAL' | 'LITTLE' | 'WHEELCHAIR'
export type Food = 'VEGETARIAN' | 'JAIN' | 'VEGAN' | 'HALAL'

/** What the people who travel need */
export interface Needs {
  /** The children are part of the number of travellers. */
  childAges: number[]
  /** How many are 60 or older */
  seniors: number
  walking: Walking
  food: Food[]
  /** Allergies and other wishes */
  foodNote: string | null
}

export interface PlanRequest {
  origin: string
  destination: string
  startDate: string
  endDate: string
  travelers: number
  budget: number | null
  transport: Transport
  comfort: Comfort
  pace: Pace
  interests: Interest[]
  needs: Needs
}

/** What the server is doing while it makes a plan, in this order */
export type PlanStep = 'TOWNS' | 'HOTELS' | 'SIGHTS' | 'TRAVEL' | 'COSTS'

export interface Place {
  id: string
  name: string
  address: string
  latitude: number
  longitude: number
}

export interface PlanItem {
  type: string
  title: string
  note: string | null
  start: string
  end: string | null
  place: Place | null
  cost: number
  costSource: 'PROVIDER' | 'CHECKED' | 'ESTIMATE' | 'NONE'
}

export interface PlanDay {
  number: number
  date: string
  title: string
  weather: {
    summary: string
    minCelsius: number
    maxCelsius: number
    rainChancePercent: number
  } | null
  items: PlanItem[]
}

export interface TripPlan {
  title: string
  request: PlanRequest
  origin: Place
  destination: Place
  comfort: Comfort
  days: PlanDay[]
  costs: Partial<Record<string, number>>
  total: number
  alternatives: { comfort: Comfort; total: number }[]
  warnings: string[]
  /** What the weather is usually like, for days that no forecast reaches yet */
  climate: {
    minCelsius: number
    maxCelsius: number
    rainyDaysInTen: number
  } | null
}

export interface PlanningMessage {
  role: 'USER' | 'ASSISTANT'
  content: string
}

export interface PlanningSession {
  id: number
  title: string
  tripId: number | null
  messages: PlanningMessage[]
  plan: TripPlan | null
}

/** A plan made without an account. Whoever knows the key can open it. */
export interface GuestPlan {
  key: string
  plan: TripPlan
}

export interface PlanningSummary {
  id: number
  title: string
  tripId: number | null
}
