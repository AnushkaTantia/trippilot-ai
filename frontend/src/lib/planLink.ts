import type { PlanRequest } from '../types/planning'
import { NO_CHOICES } from './choices'
import { MAX_TRAVELLERS, NO_NEEDS } from './needs'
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
  needs: NO_NEEDS,
  choices: NO_CHOICES,
}

type Basics = Pick<
  PlanRequest,
  'origin' | 'destination' | 'startDate' | 'endDate' | 'travelers' | 'needs'
>

/** The planning page with these answers filled in. It survives signing in, and can be shared. */
export function planLink(answers: Partial<Basics>): string {
  const params = new URLSearchParams()
  if (answers.origin) params.set('from', answers.origin)
  if (answers.destination) params.set('to', answers.destination)
  if (answers.startDate) params.set('start', answers.startDate)
  if (answers.endDate) params.set('end', answers.endDate)
  if (answers.travelers) params.set('people', String(answers.travelers))
  if (answers.needs?.childAges.length) params.set('ages', answers.needs.childAges.join(','))
  if (answers.needs?.seniors) params.set('seniors', String(answers.needs.seniors))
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
  const count = (name: string, min: number, max: number, usual: number) => {
    const value = Number(params.get(name) ?? usual)
    return Number.isInteger(value) && value >= min && value <= max ? value : usual
  }
  const travelers = count('people', 1, MAX_TRAVELLERS, 2)
  const ages = text('ages')
  const childAges =
    /^\d{1,2}(,\d{1,2})*$/.test(ages) && ages.split(',').every((age) => Number(age) <= 17)
      ? ages.split(',').map(Number).slice(0, travelers - 1)
      : []
  return {
    ...EMPTY_REQUEST,
    origin: text('from'),
    destination: text('to'),
    startDate: date('start'),
    endDate: date('end'),
    travelers,
    needs: { ...NO_NEEDS, childAges, seniors: count('seniors', 0, travelers - childAges.length, 0) },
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
