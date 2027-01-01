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

/** Sends a request, and throws what the server has against it. */
async function request(endpoint: string, options: ApiRequestOptions): Promise<Response> {
  const { token, headers, baseUrl = API_BASE_URL, ...requestOptions } = options

  const send = (newest?: string) =>
    reachServer(`${baseUrl}${endpoint}`, {
      ...requestOptions,
      headers: {
        // For a form with files, the browser writes this line itself.
        ...(options.body instanceof FormData ? {} : { 'Content-Type': 'application/json' }),
        ...(newest ? { Authorization: `Bearer ${newest}` } : {}),
        ...headers,
      },
    })
  const response = await (token ? sendSignedIn(send) : send())

  if (!response.ok) {
    throw await toApiError(response)
  }
  return response
}

export async function apiRequest<T>(
  endpoint: string,
  options: ApiRequestOptions = {},
): Promise<T> {
  const response = await request(endpoint, options)
  // Some successful answers have no body.
  const body = await response.text()
  return (body ? JSON.parse(body) : undefined) as T
}

export async function apiFile(endpoint: string, token: string): Promise<Blob> {
  const response = await request(endpoint, { token })
  return response.blob()
}
