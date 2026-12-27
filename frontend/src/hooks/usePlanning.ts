import { useEffect, useRef, useState } from 'react'

import type { PlanRequest, PlanStep } from '../types/planning'
import { useAction } from './useAction'

export interface PlanInProgress {
  request: PlanRequest
  step: PlanStep
}

/** Makes one plan at a time and remembers how far it is. */
export function usePlanning() {
  const { error, run } = useAction()
  const [inProgress, setInProgress] = useState<PlanInProgress | null>(null)
  const isOnPage = useRef(false)

  useEffect(() => {
    isOnPage.current = true
    return () => {
      isOnPage.current = false
    }
  }, [])

  /** `show` is only called if the user is still on the page. The plan is kept on the server anyway. */
  function start<T>(
    request: PlanRequest,
    make: (onStep: (step: PlanStep) => void) => Promise<T>,
    show: (made: T) => void,
  ) {
    void run(async () => {
      setInProgress({ request, step: 'TOWNS' })
      try {
        const made = await make((step) => setInProgress({ request, step }))
        if (isOnPage.current) show(made)
      } finally {
        setInProgress(null)
      }
    })
  }

  return { inProgress, error, start }
}
