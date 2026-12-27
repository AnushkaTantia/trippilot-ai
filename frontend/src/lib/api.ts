export const API_BASE_URL =
  import.meta.env.VITE_API_BASE_URL ?? 'http://localhost:8080'

export const NOTIFICATION_BASE_URL =
  import.meta.env.VITE_NOTIFICATION_BASE_URL ?? 'http://localhost:8091'

interface ApiRequestOptions extends RequestInit {
  token?: string
  baseUrl?: string
}

/** RFC 9457 error body returned by the backend. */
interface ProblemDetail {
  detail?: string
  errors?: Record<string, string>
}

export class ApiError extends Error {
  readonly status: number
  readonly fieldErrors: Record<string, string>

  constructor(
    message: string,
    status: number,
    fieldErrors: Record<string, string> = {},
  ) {
    super(message)
    this.name = 'ApiError'
    this.status = status
    this.fieldErrors = fieldErrors
  }
}

let sessionExpired: () => void = () => undefined

/** The login token stops working after a while. The listener asks the user to sign in again. */
export function onSessionExpired(listener: () => void) {
  sessionExpired = listener
}

function messageFor(status: number): string {
  return status >= 500
    ? 'TripPilot has a problem right now. Please try again in a minute.'
    : 'Something went wrong. Please try again.'
}

/** Like fetch, but says in plain words when the server cannot be reached. */
export async function reachServer(url: string, options: RequestInit): Promise<Response> {
  try {
    return await fetch(url, options)
  } catch (error) {
    if (options.signal?.aborted) throw error
    throw new ApiError(
      'We cannot reach TripPilot. Check your internet connection and try again.',
      0,
    )
  }
}

export async function toApiError(
  response: Response,
  isSignedIn = false,
): Promise<ApiError> {
  const problem: ProblemDetail | null = await response.json().catch(() => null)
  if (response.status === 401 && isSignedIn) sessionExpired()

  return new ApiError(
    problem?.detail ?? messageFor(response.status),
    response.status,
    problem?.errors,
  )
}

export async function apiRequest<T>(
  endpoint: string,
  options: ApiRequestOptions = {},
): Promise<T> {
  const { token, headers, baseUrl = API_BASE_URL, ...requestOptions } = options

  const response = await reachServer(`${baseUrl}${endpoint}`, {
    ...requestOptions,
    headers: {
      'Content-Type': 'application/json',
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
      ...headers,
    },
  })

  if (!response.ok) {
    throw await toApiError(response, Boolean(token) && baseUrl === API_BASE_URL)
  }

  // Some successful answers have no body.
  const body = await response.text()
  return (body ? JSON.parse(body) : undefined) as T
}
