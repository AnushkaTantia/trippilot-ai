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
  title?: string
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

export async function toApiError(response: Response): Promise<ApiError> {
  const problem: ProblemDetail | null = await response.json().catch(() => null)

  return new ApiError(
    problem?.detail ??
      problem?.title ??
      `Request failed with status ${response.status}`,
    response.status,
    problem?.errors,
  )
}

export async function apiRequest<T>(
  endpoint: string,
  options: ApiRequestOptions = {},
): Promise<T> {
  const { token, headers, baseUrl = API_BASE_URL, ...requestOptions } = options

  const response = await fetch(`${baseUrl}${endpoint}`, {
    ...requestOptions,
    headers: {
      'Content-Type': 'application/json',
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
      ...headers,
    },
  })

  if (!response.ok) {
    throw await toApiError(response)
  }

  // Some successful answers have no body.
  const body = await response.text()
  return (body ? JSON.parse(body) : undefined) as T
}
