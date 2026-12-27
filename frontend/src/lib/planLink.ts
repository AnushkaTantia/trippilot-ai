import type { PlanRequest } from '../types/planning'
import { today } from './trips'

export const EMPTY_REQUEST: PlanRequest = {
  origin: '',
  destination: '',
  startDate: '',
  endDate: '',
  travelers: 2,
  budget: null,
  transport: 'ANY',
  comfort: 'STANDARD',
  pace: 'MODERATE',
  interests: [],
}

type Basics = Pick<
  PlanRequest,
  'origin' | 'destination' | 'startDate' | 'endDate' | 'travelers'
>

/** The planning page with these answers filled in. It survives signing in, and can be shared. */
export function planLink(answers: Partial<Basics>): string {
  const params = new URLSearchParams()
  if (answers.origin) params.set('from', answers.origin)
  if (answers.destination) params.set('to', answers.destination)
  if (answers.startDate) params.set('start', answers.startDate)
  if (answers.endDate) params.set('end', answers.endDate)
  if (answers.travelers) params.set('people', String(answers.travelers))
  return `/plan?${params}`
}

/** The answers in such a link. People can change a link, so nothing in it is trusted. */
export function readPlanLink(params: URLSearchParams): PlanRequest | null {
  if (!params.has('from') && !params.has('to')) return null
  const text = (name: string) => (params.get(name) ?? '').trim().slice(0, 150)
  const date = (name: string) => {
    const value = text(name)
    return /^\d{4}-\d{2}-\d{2}$/.test(value) && value >= today() ? value : ''
  }
  const people = Number(params.get('people'))
  return {
    ...EMPTY_REQUEST,
    origin: text('from'),
    destination: text('to'),
    startDate: date('start'),
    endDate: date('end'),
    travelers: Number.isInteger(people) && people >= 1 && people <= 12 ? people : 2,
  }
}

/** Whether there is enough to start planning without another question. */
export function isComplete(request: PlanRequest): boolean {
  return Boolean(
    request.origin &&
      request.destination &&
      request.startDate &&
      request.endDate >= request.startDate,
  )
}
