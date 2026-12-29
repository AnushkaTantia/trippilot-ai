import type { HotelInfo, PriceRange, TrainRide } from './planning'
import type { Berth, Gender, Meal, Seat } from './travellers'

export interface ItineraryItem {
  id: number
  itemType: string
  title: string
  description: string | null
  startTime: string | null
  endTime: string | null
  locationName: string | null
  latitude: number | null
  longitude: number | null
  estimatedCost: number | null
  costSource: string | null
}

export interface ItineraryDay {
  id: number
  dayNumber: number
  itineraryDate: string
  title: string | null
  items: ItineraryItem[]
}

export interface Itinerary {
  id: number
  version: number
  title: string
  summary: string | null
  generationSource: string
  days: ItineraryDay[]
}

export type CheckoutStatus =
  | 'PENDING_PAYMENT' | 'EXPIRED' | 'PAID' | 'BOOKING' | 'CONFIRMED'
  | 'COMPENSATING' | 'REFUNDED' | 'CANCELLING' | 'CANCELLED'

export interface Checkout {
  id: number
  tripId: number
  status: CheckoutStatus
  total: number
  currency: string
  gateway: 'DEMO' | 'RAZORPAY'
  gatewayKey: string
  orderId: string
  failureReason: string | null
  refunded: boolean
  bookings: {
    id: number
    type: string
    title: string
    price: number
    startsAt: string | null
    status: 'PENDING' | 'BOOKED' | 'FAILED' | 'CANCELLED'
    reference: string | null
  }[]
}

export interface BookingSite {
  name: string
  url: string
}

/** Somebody who comes along. The date of birth is only there for people who may see it. */
export interface TripTraveller {
  id: number
  name: string
  birthDate: string | null
  /** On the first day of the trip */
  age: number
  gender: Gender
  berth: Berth | null
  seat: Seat | null
  meal: Meal | null
  savedBy: string
  mine: boolean
}

export interface TripTravellers {
  /** How many people the trip is planned for */
  places: number
  travellers: TripTraveller[]
}

/** With RAC you may travel, with WAITING you may not. */
export type TicketStatus = 'CONFIRMED' | 'RAC' | 'WAITING'

export interface OwnBooking {
  id: number
  type: string
  title: string
  startsAt: string
  reference: string | null
  amount: number | null
  /** Only for trains, and null if nobody said */
  ticketStatus: TicketStatus | null
}

export interface ToBook {
  offerId: number
  type: 'FLIGHT' | 'TRAIN' | 'BUS' | 'HOTEL' | 'CAB' | 'RESTAURANT'
  title: string
  startsAt: string
  /** Book it before the trip, not on the day. */
  ahead: boolean
  estimate: number
  /** Null if the price is exact */
  range: PriceRange | null
  details: {
    from: string | null
    to: string | null
    departure: string
    arrival: string | null
    travelClass: string | null
    checkIn: string | null
    checkOut: string | null
    rooms: number | null
    travelers: number
    childAges: number[]
    trains: TrainRide[]
    hotel: HotelInfo | null
  }
  /** Set while it is too early to book. */
  opensOn: string | null
  sites: BookingSite[]
  booking: OwnBooking | null
}

export interface OwnBookingList {
  toBook: ToBook[]
  notInPlan: OwnBooking[]
}

export interface BookingOverview {
  demoBooking: boolean
  offers: {
    id: number
    type: string
    provider: string
    title: string
    price: number
    startsAt: string | null
  }[]
  total: number
  pricesExpired: boolean
  checkout: Checkout | null
}

export interface Member {
  userId: number
  name: string
  role: 'OWNER' | 'EDITOR' | 'VIEWER'
  preferences: string | null
  personalBudget: number | null
  you: boolean
}

export interface Comment {
  id: number
  author: string
  text: string
  createdAt: string
}

export interface Votes {
  itemId: number
  up: number
  down: number
  mine: number
}

export interface Expenses {
  expenses: {
    id: number
    title: string
    amount: number
    paidBy: number
    paidByName: string
    fromBooking: boolean
  }[]
  total: number
  budget: number | null
  settlement: { from: string; to: string; amount: number }[]
}

export interface Disruption {
  id: number
  status: 'PROPOSED' | 'INFO' | 'RESOLVED' | 'DISMISSED'
  summary: string
  changes: {
    action: 'MOVE' | 'LATER' | 'CANCEL' | 'SKIP'
    title: string
    from: string
    to: string | null
  }[]
}

export interface Preferences {
  travelStyle: string | null
  preferredTransport: string | null
  preferredBudgetLevel: string | null
  dietary: string[]
  accessibility: string[]
}

export interface Notification {
  id: number
  tripId: number
  title: string
  message: string
  visibleAt: string
  read: boolean
}
