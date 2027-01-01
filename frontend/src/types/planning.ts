export type Transport = 'ANY' | 'TRAIN' | 'BUS' | 'FLIGHT' | 'ROAD'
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

/** What people take care of themselves */
export type Skip = 'CABS' | 'FOOD'

/** EVENT is something of their own, such as a wedding. */
export type StopKind = 'VISIT' | 'LUNCH' | 'DINNER' | 'EVENT'

export interface DayStop {
  kind: StopKind
  /** The sight or the restaurant. Lunch and events have none. */
  placeId: string | null
  title: string
  /** "09:30", or null for as soon as they can be there */
  start: string | null
  /** Null for as long as people usually stay */
  minutes: number | null
}

/** One day as somebody arranged it by hand */
export interface DayPlan {
  date: string
  stops: DayStop[]
}

/** What people decided themselves. TripPilot chooses everything that is null. "OWN" is a ticket, car or bed they have. */
export interface Choices {
  outbound: string | null
  inbound: string | null
  hotel: string | null
  /** When they get there, and when they leave, if they have their own way to travel */
  arriveAt: string | null
  leaveAt: string | null
  skip: Skip[]
  /** Empty until somebody changes a day by hand. From then on it has every day. */
  days: DayPlan[]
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
  choices: Choices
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

/** Between which prices something usually is */
export interface PriceRange {
  low: number
  high: number
}

/** One train that people sit in. A journey with a change has two. */
export interface TrainRide {
  number: string
  name: string
  from: string
  to: string
  departure: string
  arrival: string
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
  offer: {
    details: {
      trains?: TrainRide[]
      /** "2026-12" */
      pricesAsOf?: string
    }
  } | null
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
  /** Null in plans from before we knew it */
  range: PriceRange | null
  /** How much of the total is GST. Null in plans from before we knew it */
  taxes: number | null
  alternatives: { comfort: Comfort; total: number }[]
  warnings: string[]
  /** What the weather is usually like, for days that no forecast reaches yet */
  climate: {
    minCelsius: number
    maxCelsius: number
    rainyDaysInTen: number
  } | null
}

/** The price for everybody in one class of a train or bus, or in one kind of car */
export interface Fare {
  key: string
  name: string
  price: number
  /** Null if the price is exact */
  range: PriceRange | null
  chosen: boolean
}

export interface JourneyOption {
  type: 'FLIGHT' | 'TRAIN' | 'BUS' | 'CAB'
  from: string
  to: string
  departure: string
  arrival: string
  minutes: number
  /** With the ways to and from the station, bus stand or airport, and the time to wait there */
  doorToDoorMinutes: number
  /** A website with the real prices */
  priceUrl: string | null
  /** Empty for everything that is not a train */
  trains: TrainRide[]
  /** False if people have to change */
  isDirect: boolean
  fares: Fare[]
}

export type Facility =
  | 'WIFI' | 'AIR_CONDITIONING' | 'BREAKFAST' | 'RESTAURANT' | 'PARKING' | 'POOL' | 'LIFT' | 'CARDS' | 'UPI'

/** What the open map knows about a hotel, which is often little */
export interface HotelInfo {
  address?: string
  stars?: number
  rooms?: number
  checkIn?: string
  checkOut?: string
  phone?: string
  website?: string
  facilities: Facility[]
}

export interface HotelOption {
  id: string
  name: string
  kilometres: number
  comfort: Comfort
  /** False for most hotels, whose names say nothing about it */
  comfortKnown: boolean
  checkIn: string
  checkOut: string
  nights: number
  rooms: number
  perNight: number
  price: number
  range: PriceRange | null
  /** Only true if the map says so */
  stepFree: boolean
  about: HotelInfo | null
  priceUrl: string
  reviewsUrl: string
  chosen: boolean
}

/** What people can choose from, the best for them first */
export interface TripOptions {
  outbound: JourneyOption[]
  inbound: JourneyOption[]
  hotels: HotelOption[]
}

export interface SightOption {
  id: string
  name: string
  kinds: Interest[]
  /** From the middle of the town */
  kilometres: number
  note: string
  /** The days of the trip on which it is closed */
  closedOn: string[]
}

export interface RestaurantOption {
  id: string
  name: string
  kilometres: number
  note: string | null
}

/** What people can add to their days, the best known sights first */
export interface TripPlaces {
  sights: SightOption[]
  restaurants: RestaurantOption[]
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
