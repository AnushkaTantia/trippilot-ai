import { apiRequest } from '../lib/api'

/** Who runs this website. Without an address, people use the form. */
export interface Operator {
  name: string
  email: string | null
}

export type Topic = 'QUESTION' | 'PROBLEM' | 'COMPLAINT' | 'MY_DATA' | 'IDEA'

export interface ContactMessage {
  topic: Topic
  name: string
  email: string
  message: string
}

export const getOperator = () => apiRequest<Operator>('/api/v1/support')

/** Returns the number under which people can ask about their message. */
export async function sendMessage(message: ContactMessage, token?: string): Promise<string> {
  const { reference } = await apiRequest<{ reference: string }>('/api/v1/support/messages', {
    method: 'POST',
    token,
    body: JSON.stringify(message),
  })
  return reference
}
