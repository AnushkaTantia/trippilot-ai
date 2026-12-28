import { useState } from 'react'

import type { ChoiceActions } from '../lib/choices'
import type { Choices, TripPlan } from '../types/planning'
import { useAction } from './useAction'

/** Changes a plan, and remembers the one before it, to say what is different and to go back. */
export function usePlanChange(plan: TripPlan, actions: ChoiceActions | undefined) {
  const { isBusy, error, run, clearError } = useAction()
  const [last, setLast] = useState<{ before: TripPlan; after: TripPlan } | null>(null)

  function save(choices: Choices, onSaved?: () => void) {
    void run(async () => {
      if (!actions) return
      setLast(null)
      const after = await actions.save(choices)
      setLast({ before: plan, after })
      onSaved?.()
    })
  }

  // The chat can change the plan too. Then this is about an older one.
  const before = last?.after === plan ? last.before : null
  return {
    isBusy,
    error,
    before,
    save,
    clearError,
    undo: () => before && save(before.request.choices),
  }
}

export type PlanChange = ReturnType<typeof usePlanChange>
