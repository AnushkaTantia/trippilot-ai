import { useCallback, useEffect } from 'react'

import { useAuth } from '../../context/AuthContext'
import { useAction } from '../../hooks/useAction'
import { useLoad } from '../../hooks/useLoad'
import { shortDate, time } from '../../lib/format'
import { answerDisruption, getDisruptions } from '../../services/tripDetailsService'
import { primaryButton, Problem, secondaryButton } from '../ui/basics'

const REFRESH_MS = 20_000

interface DisruptionPanelProps {
  tripId: number
  onChange: () => void
}

function DisruptionPanel({ tripId, onChange }: DisruptionPanelProps) {
  const token = useAuth().token ?? ''
  const load = useCallback(() => getDisruptions(tripId, token), [tripId, token])
  const { data, reload } = useLoad(load)
  const action = useAction()

  useEffect(() => {
    const timer = setInterval(reload, REFRESH_MS)
    return () => clearInterval(timer)
  }, [reload])

  function answer(id: number, choice: 'approve' | 'dismiss') {
    void action.run(async () => {
      await answerDisruption(tripId, id, choice, token)
      reload()
      onChange()
    })
  }

  return (data ?? [])
    .filter((item) => item.status === 'PROPOSED' || item.status === 'INFO')
    .map((item) => (
      <section
        key={item.id}
        className="rounded-2xl border border-accent-300 bg-accent-50 p-5 sm:p-6"
      >
        <h2 className="text-xl font-semibold text-amber-950">{item.summary}</h2>
        {item.changes.length > 0 && (
          <>
            <p className="mt-2 text-sm text-amber-900">We suggest these changes:</p>
            <ul className="mt-2 list-disc space-y-1 pl-5 text-sm text-amber-900">
              {item.changes.map((change) => (
                <li key={`${change.title}-${change.from}`}>
                  {change.to
                    ? `Move "${change.title}" to ${shortDate(change.to)}, ${time(change.to)}`
                    : `${change.action === 'CANCEL' ? 'Cancel' : 'Skip'} "${change.title}" at ${time(change.from)}`}
                </li>
              ))}
            </ul>
          </>
        )}
        {item.status === 'PROPOSED' && (
          <div className="mt-4 flex flex-wrap gap-2">
            <button
              type="button"
              className={primaryButton}
              disabled={action.isBusy}
              onClick={() => answer(item.id, 'approve')}
            >
              Approve changes
            </button>
            <button
              type="button"
              className={secondaryButton}
              disabled={action.isBusy}
              onClick={() => answer(item.id, 'dismiss')}
            >
              Keep my plan
            </button>
          </div>
        )}
        <div className="mt-3">
          <Problem text={action.error} />
        </div>
      </section>
    ))
}

export default DisruptionPanel
