import { Pencil, Route, X } from 'lucide-react'
import { useEffect, useRef, useState, type ReactNode } from 'react'

import type { PlanInProgress } from '../../hooks/usePlanning'
import type { ChoiceActions } from '../../lib/choices'
import type { TripPlan } from '../../types/planning'
import { Card, EmptyState, Loading, secondaryButton } from '../ui/basics'
import PlanProgress from './PlanProgress'
import PlanView from './PlanView'

interface PlannerLayoutProps {
  /** The form, or the chat */
  editor: ReactNode
  /** The chat stays beside the plan. The form is only shown when somebody wants to change the plan. */
  isChatting: boolean
  /** More to choose from before there is a plan */
  aside?: ReactNode
  plan: TripPlan | null
  /** A saved plan is being opened. */
  isOpening: boolean
  inProgress: PlanInProgress | null
  action: ReactNode
  actionNote?: string
  /** To compare and choose. Left out for a saved plan. */
  choices?: ChoiceActions
  /** What went wrong with the plan on the screen */
  problem?: ReactNode
}

/** Where the form, the chat, the progress and the plan are on the planning page. */
function PlannerLayout({
  editor,
  isChatting,
  aside,
  plan,
  isOpening,
  inProgress,
  action,
  actionNote,
  choices,
  problem,
}: PlannerLayoutProps) {
  const [isChanging, setIsChanging] = useState(false)
  const [shownPlan, setShownPlan] = useState(plan)
  const editorBox = useRef<HTMLDivElement>(null)
  const title = useRef<HTMLHeadingElement>(null)
  const wasPlanning = useRef(false)
  const isPlanning = inProgress !== null

  // The form has done its work when there is a new plan.
  if (plan !== shownPlan) {
    setShownPlan(plan)
    setIsChanging(false)
  }

  // The button that was pressed is gone, so the keyboard and screen readers go on with the plan.
  useEffect(() => {
    if (isPlanning) window.scrollTo({ top: 0, behavior: 'instant' })
    else if (wasPlanning.current) title.current?.focus({ preventScroll: true })
    wasPlanning.current = isPlanning
  }, [isPlanning])

  const isWaiting = isPlanning || isOpening
  const hasEditor = !isWaiting && (!plan || isChatting || isChanging)
  const isBeside = hasEditor && (!plan || isChatting)

  return (
    <div
      className={
        isBeside
          ? 'grid grid-cols-1 items-start gap-6 lg:grid-cols-[minmax(0,5fr)_minmax(0,7fr)]'
          : 'space-y-6'
      }
    >
      {/* Only hidden, so that the answers are still there if the plan cannot be made. */}
      <div ref={editorBox} hidden={!hasEditor} className="scroll-mt-24 space-y-6">
        <Card title={plan ? 'Change this plan' : undefined}>{editor}</Card>
        {!plan && aside}
      </div>

      {/* On a phone a finished plan is more important than the chat. */}
      <div className={isBeside && plan ? 'order-first lg:order-none' : ''}>
        {inProgress && <PlanProgress {...inProgress} />}
        {isOpening && !isPlanning && (
          <>
            <p role="status" className="mb-5 text-lg text-slate-700">
              Opening your plan...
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
        {problem && <div className="mb-5">{problem}</div>}
        {plan && !isWaiting && (
          <PlanView
            plan={plan}
            titleRef={title}
            action={action}
            actionNote={actionNote}
            choices={choices}
            changeButton={
              isChatting ? (
                <button
                  type="button"
                  onClick={() => editorBox.current?.scrollIntoView()}
                  className={`${secondaryButton} lg:hidden`}
                >
                  <Pencil aria-hidden className="size-4.5" />
                  Change it in the chat
                </button>
              ) : (
                <button
                  type="button"
                  aria-expanded={isChanging}
                  onClick={() => setIsChanging(!isChanging)}
                  className={secondaryButton}
                >
                  {isChanging ? (
                    <X aria-hidden className="size-4.5" />
                  ) : (
                    <Pencil aria-hidden className="size-4.5" />
                  )}
                  {isChanging ? 'Keep it as it is' : 'Change this plan'}
                </button>
              )
            }
          />
        )}
      </div>
    </div>
  )
}

export default PlannerLayout
