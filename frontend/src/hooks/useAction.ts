import { useState } from 'react'

import { errorText } from '../lib/format'

/** Runs one action at a time and remembers whether it is running or failed. */
export function useAction() {
  const [isBusy, setIsBusy] = useState(false)
  const [error, setError] = useState<string | null>(null)

  async function run(action: () => Promise<void>) {
    if (isBusy) return
    setIsBusy(true)
    setError(null)
    try {
      await action()
    } catch (err) {
      setError(errorText(err))
    } finally {
      setIsBusy(false)
    }
  }

  return { isBusy, error, run, clearError: () => setError(null) }
}
