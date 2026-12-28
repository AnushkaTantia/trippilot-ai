import { API_BASE_URL, reachServer, toApiError } from './http'
import { sendSignedIn } from './session'

interface EventRequest {
  token?: string
  body: unknown
  signal?: AbortSignal
  onEvent: (name: string, data: string) => void
}

/**
 * Sends a request and reads the answer piece by piece. EventSource cannot send a login token or a
 * body, so the server-sent events are read from a normal request. An "error" event becomes an error.
 */
export async function postForEvents(
  path: string,
  { token, body, signal, onEvent }: EventRequest,
): Promise<void> {
  const send = (newest?: string) =>
    reachServer(`${API_BASE_URL}${path}`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Accept: 'text/event-stream, application/problem+json',
        ...(newest ? { Authorization: `Bearer ${newest}` } : {}),
      },
      body: JSON.stringify(body),
      signal,
    })
  const response = await (token ? sendSignedIn(send) : send())
  if (!response.ok || !response.body) {
    throw await toApiError(response)
  }

  const reader = response.body.pipeThrough(new TextDecoderStream()).getReader()
  let buffer = ''
  let finished = false

  while (true) {
    const piece = await reader.read().catch((error: unknown) => {
      if (signal?.aborted) throw error
      return { done: true, value: undefined }
    })
    if (piece.done || piece.value === undefined) break
    buffer += piece.value

    // Events are separated by an empty line; the last piece may be incomplete.
    const events = buffer.split('\n\n')
    buffer = events.pop() ?? ''

    for (const event of events) {
      const lines = event.split('\n')
      const name = lines.find((line) => line.startsWith('event:'))?.slice(6).trim() ?? ''
      const data = lines
        .filter((line) => line.startsWith('data:'))
        .map((line) => line.slice(5))
        .join('\n')

      if (name === 'error') throw new Error(data)
      onEvent(name, data)
      if (name === 'done') finished = true
    }
  }

  if (!finished) {
    throw new Error('The connection was lost. Check your internet connection and try again.')
  }
}
