import { useCallback, useEffect, useState } from 'react'

import { ApiError } from '../lib/api'
import { errorText } from '../lib/format'

interface LoadState<T> {
  data: T | null
  error: string | null
  /** The server says it is not there, so trying again does not help. */
  isMissing: boolean
}

/** Loads data when the component appears and whenever `load` changes. Wrap `load` in useCallback. */
export function useLoad<T>(load: () => Promise<T>) {
  const [state, setState] = useState<LoadState<T>>({
    data: null,
    error: null,
    isMissing: false,
  })
  const [version, setVersion] = useState(0)

  useEffect(() => {
    let cancelled = false

    load().then(
      (data) => {
        if (!cancelled) setState({ data, error: null, isMissing: false })
      },
      (error: unknown) => {
        if (cancelled) return
        const isMissing = error instanceof ApiError && error.status === 404
        setState((old) => ({ ...old, error: errorText(error), isMissing }))
      },
    )

    return () => {
      cancelled = true
    }
  }, [load, version])

  const reload = useCallback(() => setVersion((old) => old + 1), [])

  return { ...state, reload }
}
