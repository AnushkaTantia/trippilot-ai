import { API_BASE_URL, reachServer, toApiError } from './http'
import { sendSignedIn } from './session'

export { ApiError } from './http'

export const NOTIFICATION_BASE_URL =
  import.meta.env.VITE_NOTIFICATION_BASE_URL ?? 'http://localhost:8091'

interface ApiRequestOptions extends RequestInit {
  /** Any token means "as the person who is signed in". The newest one is sent. */
  token?: string
  baseUrl?: string
}

export async function apiRequest<T>(
  endpoint: string,
  options: ApiRequestOptions = {},
): Promise<T> {
  const { token, headers, baseUrl = API_BASE_URL, ...requestOptions } = options

  const send = (newest?: string) =>
    reachServer(`${baseUrl}${endpoint}`, {
      ...requestOptions,
      headers: {
        'Content-Type': 'application/json',
        ...(newest ? { Authorization: `Bearer ${newest}` } : {}),
        ...headers,
      },
    })
  const response = await (token ? sendSignedIn(send) : send())

  if (!response.ok) {
    throw await toApiError(response)
  }

  // Some successful answers have no body.
  const body = await response.text()
  return (body ? JSON.parse(body) : undefined) as T
}
