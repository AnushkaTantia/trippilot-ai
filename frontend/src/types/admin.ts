export interface Alarm {
  name: string
  title: string
  text: string
  startedAt: string
  endedAt: string | null
}

export interface Hour {
  startedAt: string
  requests: number
  /** Failed because of us */
  errors: number
  slow: number
  /** More than one address may ask for */
  refused: number
}

export interface Overview {
  alarms: Alarm[]
  numbers: {
    people: number
    newPeople: number
    trips: number
    newTrips: number
    visitorPlans: number
    ownBookings: number
    aiTokensToday: number
    openMessages: number
    openMistakes: number
    stuckPayments: number
  }
  hours: Hour[]
  parts: { name: string; state: 'OK' | 'PROBLEM' | 'OFF'; text: string }[]
}

export interface Mistake {
  id: number
  source: 'SERVER' | 'BROWSER'
  type: string
  place: string
  message: string
  stack: string
  requestId: string | null
  times: number
  firstSeenAt: string
  lastSeenAt: string
  solvedAt: string | null
}

export interface Problems {
  alarms: Alarm[]
  mistakes: Mistake[]
  payments: { id: number; tripTitle: string; status: string; attempts: number; nextRunAt: string }[]
}

export interface FoundPerson {
  id: number
  name: string
  email: string
  status: string
  joinedAt: string
}

export interface FoundPayment {
  id: number
  tripTitle: string
  person: string
  total: number
  refunded: number
  status: string
  createdAt: string
}

export interface FoundMessage {
  reference: string
  name: string
  topic: string
  createdAt: string
  closedAt: string | null
}

export interface Found {
  people: FoundPerson[]
  payments: FoundPayment[]
  messages: FoundMessage[]
}

/** What somebody of our team did with an account or a payment */
export interface AdminAction {
  action: 'LOOKED' | 'BLOCKED' | 'UNBLOCKED' | 'SIGNED_OUT' | 'PAID_BACK' | 'CANCELLED'
  admin: string | null
  amount: number | null
  reason: string | null
  createdAt: string
}

export interface Person {
  account: FoundPerson & { devices: number; lastSeenAt: string | null }
  isAdmin: boolean
  trips: {
    id: number
    title: string
    startDate: string
    endDate: string
    status: string
    role: 'OWNER' | 'EDITOR' | 'VIEWER'
    people: number
    ownBookings: number
  }[]
  payments: FoundPayment[]
  messages: FoundMessage[]
  history: AdminAction[]
}

export interface Payment {
  payment: FoundPayment
  details: {
    personId: number
    gateway: string
    orderId: string | null
    paymentId: string | null
    refundId: string | null
    goodwill: number
    failureReason: string | null
    attempts: number
    nextRunAt: string | null
  }
  /** What is left of the payment */
  canPayBack: number
  canCancel: boolean
  bookings: {
    id: number
    type: string
    title: string
    price: number
    startsAt: string
    status: string
    reference: string | null
    charge: number | null
  }[]
  history: AdminAction[]
}

export interface ReceivedMessage extends FoundMessage {
  userId: number | null
  email: string
  message: string
  answerBy: string
  answer: string | null
}
