import type { AdminAction } from '../types/admin'

export const TOPIC_NAMES: Record<string, string> = {
  QUESTION: 'Question',
  PROBLEM: 'Something does not work',
  COMPLAINT: 'Complaint',
  MY_DATA: 'My data',
  IDEA: 'Idea',
}

export const PAYMENT_STATES: Record<string, string> = {
  PENDING_PAYMENT: 'Waits for payment',
  EXPIRED: 'Not paid in time',
  PAID: 'Paid',
  BOOKING: 'Being booked',
  CONFIRMED: 'Booked',
  COMPENSATING: 'Being undone',
  REFUNDED: 'Failed and paid back',
  CANCELLING: 'Being cancelled',
  CANCELLED: 'Cancelled',
}

export const ACTION_NAMES: Record<AdminAction['action'], string> = {
  LOOKED: 'Looked at it',
  BLOCKED: 'Blocked the account',
  UNBLOCKED: 'Opened the account again',
  SIGNED_OUT: 'Signed out all devices',
  PAID_BACK: 'Paid back',
  CANCELLED: 'Cancelled without charges',
}

/** "BEING_BOOKED" as "Being booked", for names that have no better words here */
export const inWords = (name: string) =>
  name.charAt(0) + name.slice(1).toLowerCase().replaceAll('_', ' ')

const NICE_STEPS = [1, 2, 5]

/** Round numbers for the side of a chart, from 0 to at least the largest value, in two to four steps. */
export function niceTicks(largest: number): number[] {
  let size = 1
  for (;;) {
    for (const nice of NICE_STEPS) {
      const step = nice * size
      const steps = Math.max(2, Math.ceil(largest / step))
      if (steps <= 4) return Array.from({ length: steps + 1 }, (_, index) => index * step)
    }
    size *= 10
  }
}
