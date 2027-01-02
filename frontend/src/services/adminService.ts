import { apiRequest } from '../lib/api'
import type { Found, Overview, Payment, Person, Problems, ReceivedMessage } from '../types/admin'

const read = <T>(path: string, token: string) => apiRequest<T>(`/api/v1/admin/${path}`, { token })

const send = <T = void>(path: string, token: string, body: unknown = {}) =>
  apiRequest<T>(`/api/v1/admin/${path}`, { method: 'POST', token, body: JSON.stringify(body) })

/** Every change to a person or a payment needs a reason, and the password again. */
export interface Step {
  reason: string
  password: string
}

export const getOverview = (token: string) => read<Overview>('overview', token)

export const getProblems = (token: string) => read<Problems>('problems', token)

export const markSolved = (mistakeId: number, token: string) => send(`mistakes/${mistakeId}/solved`, token)

export const find = (text: string, token: string) => send<Found>('search', token, { text })

export const getPerson = (id: string, token: string) => read<Person>(`people/${id}`, token)

export const changePerson = (id: number, change: 'block' | 'unblock' | 'sign-out', step: Step, token: string) =>
  send(`people/${id}/${change}`, token, step)

export const getPayment = (id: string, token: string) => read<Payment>(`payments/${id}`, token)

export const payBack = (id: number, amount: number, step: Step, token: string) =>
  send(`payments/${id}/pay-back`, token, { ...step, amount })

export const cancelPayment = (id: number, step: Step, token: string) => send(`payments/${id}/cancel`, token, step)

export const getMessages = (token: string) => read<ReceivedMessage[]>('messages', token)

export const answerMessage = (reference: string, text: string, token: string) =>
  send(`messages/${reference}/answer`, token, { text })

export const closeMessage = (reference: string, token: string) => send(`messages/${reference}/close`, token)
