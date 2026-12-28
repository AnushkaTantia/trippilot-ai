import { Undo2 } from 'lucide-react'
import { useEffect, useRef } from 'react'

import type { PlanChange } from '../../hooks/usePlanChange'
import { money } from '../../lib/format'
import type { TripPlan } from '../../types/planning'
import { Notice, Problem, textButton } from '../ui/basics'

function difference(before: number, after: number) {
  if (Math.round(before) === Math.round(after)) return 'It costs the same as before.'
  return `It costs ${money(Math.abs(after - before))} ${after < before ? 'less' : 'more'} than before.`
}

/** What a change means for the plan, and a way back. */
function ChangeMessage({ plan, change }: { plan: TripPlan; change: PlanChange }) {
  const { isBusy, error, before, undo } = change
  const message = useRef<HTMLDivElement>(null)

  // The change can start further down, in the days of the plan.
  useEffect(() => {
    if (before) message.current?.scrollIntoView({ block: 'center' })
  }, [before])

  const news = before ? plan.warnings.filter((warning) => !before.warnings.includes(warning)) : []

  return (
    <div ref={message} aria-live="polite" className="empty:hidden">
      {isBusy && <Notice tone="info">Changing your plan. This takes a few seconds.</Notice>}
      {!isBusy && <Problem text={error} />}
      {!isBusy && before && (
        <Notice tone="success">
          <p>Your plan is changed. {difference(before.total, plan.total)}</p>
          {news.length > 0 && (
            <ul className="mt-1 list-disc space-y-1 pl-5">
              {news.map((text) => (
                <li key={text}>{text}</li>
              ))}
            </ul>
          )}
          <button type="button" onClick={undo} className={`${textButton} min-h-11`}>
            <Undo2 aria-hidden className="size-4.5" />
            Undo this change
          </button>
        </Notice>
      )}
    </div>
  )
}

export default ChangeMessage
