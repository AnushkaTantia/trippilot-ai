import { useCallback, useEffect, useState } from 'react'

import { errorText } from '../lib/format'

interface LoadState<T> {
  data: T | null
  error: string | null
}

/** Loads data when the component appears and whenever `load` changes. Wrap `load` in useCallback. */
export function useLoad<T>(load: () => Promise<T>) {
  const [state, setState] = useState<LoadState<T>>({ data: null, error: null })
  const [version, setVersion] = useState(0)

  useEffect(() => {
    let cancelled = false

    load().then(
      (data) => {
        if (!cancelled) setState({ data, error: null })
      },
      (error: unknown) => {
        if (!cancelled) setState((old) => ({ ...old, error: errorText(error) }))
      },
    )

    return () => {
      cancelled = true
    }
  }, [load, version])

  const reload = useCallback(() => setVersion((old) => old + 1), [])

  return { ...state, reload }
}
