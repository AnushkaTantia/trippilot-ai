import { Route } from 'lucide-react'
import type { ReactNode, Ref } from 'react'

import type { TripPlan } from '../../types/planning'
import { EmptyState, Loading } from '../ui/basics'
import PlanView from './PlanView'

interface PlanAreaProps {
  ref: Ref<HTMLDivElement>
  plan: TripPlan | null
  /** A saved plan is being opened. */
  isOpening: boolean
  /** A new plan is being made. */
  isPlanning: boolean
  /** What to do with the plan. Shown above it. */
  children: ReactNode
}

/** The side of the planning page that shows the plan, or what happens until there is one. */
function PlanArea({ ref, plan, isOpening, isPlanning, children }: PlanAreaProps) {
  const isWaiting = isOpening || isPlanning
  return (
    // On a phone a finished plan is more important than the form.
    <div
      ref={ref}
      className={`scroll-mt-24 space-y-5 ${plan ? 'order-first lg:order-none' : ''}`}
    >
      {isWaiting && (
        <>
          <p role="status" className="text-lg text-slate-700">
            {isOpening
              ? 'Opening your plan...'
              : 'Comparing trains, flights, hotels and routes. This can take a minute.'}
          </p>
          <Loading cards={2} />
        </>
      )}
      {!plan && !isWaiting && (
        <EmptyState
          icon={Route}
          title="Your plan appears here"
          text="Every day with times, places and costs. You can change it as often as you like."
        />
      )}
      {children}
      {plan && !isPlanning && <PlanView plan={plan} />}
    </div>
  )
}

export default PlanArea
