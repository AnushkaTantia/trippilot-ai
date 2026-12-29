import { useEffect } from 'react'

/** For a step that takes the place of a long form: people would otherwise see only its end. */
export function useStartAtTop() {
  // The braces matter: some browsers return a promise here, and React would take it for a clean-up function.
  useEffect(() => {
    window.scrollTo({ top: 0, behavior: 'instant' })
  }, [])
}
