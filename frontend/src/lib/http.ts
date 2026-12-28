export const API_BASE_URL =
  import.meta.env.VITE_API_BASE_URL ?? 'http://localhost:8080'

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

export async function toApiError(response: Response): Promise<ApiError> {
  const problem: ProblemDetail | null = await response.json().catch(() => null)
  return new ApiError(
    problem?.detail ?? messageFor(response.status),
    response.status,
    problem?.errors,
  )
}
