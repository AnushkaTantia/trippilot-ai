import { useCallback } from 'react'

import { useAuth } from '../../context/AuthContext'
import { useAction } from '../../hooks/useAction'
import { useLoad } from '../../hooks/useLoad'
import { PAYMENT_STATES } from '../../lib/admin'
import { fromUtc } from '../../lib/format'
import { getProblems, markSolved } from '../../services/adminService'
import type { Mistake } from '../../types/admin'
import { Card, Hint, Loading, Page, Problem, secondaryButton } from '../ui/basics'
import { Alarms, List, Row } from './parts'

function MistakeItem({ mistake, onSolved }: { mistake: Mistake; onSolved?: () => void }) {
  return (
    <li className="py-4">
      <h3 className="break-words font-semibold text-slate-900">{mistake.type}</h3>
      <p className="break-words text-slate-800">{mistake.message}</p>
      <p className="mt-1 break-words text-sm text-slate-600">
        {mistake.source === 'BROWSER' ? 'In a browser, on ' : 'On the server, in '}
        {mistake.place || 'an unknown place'}. {mistake.times.toLocaleString('en-IN')}{' '}
        {mistake.times === 1 ? 'time' : 'times'}, last {fromUtc(mistake.lastSeenAt)}, first{' '}
        {fromUtc(mistake.firstSeenAt)}.
      </p>
      {mistake.stack && (
        <details className="mt-2">
          <summary className="py-1 font-medium text-slate-800">
            Details<span className="sr-only"> of {mistake.message}</span>
          </summary>
          {mistake.requestId && (
            <p className="break-words text-sm text-slate-600">Request in the log file: {mistake.requestId}</p>
          )}
          <pre
            tabIndex={0}
            role="group"
            aria-label={`Details of ${mistake.message}`}
            className="mt-2 max-h-72 overflow-auto rounded-xl bg-slate-900 p-4 text-sm text-slate-100"
          >
            {mistake.stack}
          </pre>
        </details>
      )}
      {onSolved && (
        <button type="button" onClick={onSolved} className={`${secondaryButton} mt-3`}>
          Repaired<span className="sr-only">: {mistake.message}</span>
        </button>
      )}
    </li>
  )
}

function ProblemsView() {
  const token = useAuth().token ?? ''
  const load = useCallback(() => getProblems(token), [token])
  const { data, error, reload } = useLoad(load)
  const action = useAction()
  const open = data?.mistakes.filter((mistake) => !mistake.solvedAt) ?? []
  const solved = data?.mistakes.filter((mistake) => mistake.solvedAt) ?? []

  function solve(mistake: Mistake) {
    void action.run(async () => {
      await markSolved(mistake.id, token)
      reload()
    })
  }

  return (
    <Page
      title="Problems"
      actions={
        <button type="button" className={secondaryButton} onClick={reload}>
          Load again
        </button>
      }
    >
      <Problem text={error} onRetry={reload} />
      {!data && !error && <Loading cards={3} />}
      {data && (
        <div className="space-y-5">
          <Card title="Right now">
            <Alarms alarms={data.alarms} />
          </Card>
          <Card title="Stuck payments">
            <List empty="None. We try again by ourselves when something fails.">
              {data.payments.map((payment) => (
                <Row
                  key={payment.id}
                  to={`/admin/payments/${payment.id}`}
                  title={payment.tripTitle}
                  text={`${payment.attempts} failed, next try ${fromUtc(payment.nextRunAt)}`}
                  side={PAYMENT_STATES[payment.status] ?? payment.status}
                />
              ))}
            </List>
          </Card>
          <Card title="Mistakes in the software">
            <p className="text-slate-600">
              The same mistake is listed once. Addresses, keys and long numbers are taken out. When a repaired one
              happens again, it comes back.
            </p>
            <div className="mt-3">
              <Problem text={action.error} />
            </div>
            {open.length === 0 && <Hint>None that we know of.</Hint>}
            <ul className="divide-y divide-slate-100">
              {open.map((mistake) => (
                <MistakeItem key={mistake.id} mistake={mistake} onSolved={() => solve(mistake)} />
              ))}
            </ul>
            {solved.length > 0 && (
              <details className="mt-3">
                <summary className="py-2 font-medium text-slate-800">Repaired ({solved.length})</summary>
                <ul className="divide-y divide-slate-100">
                  {solved.map((mistake) => (
                    <MistakeItem key={mistake.id} mistake={mistake} />
                  ))}
                </ul>
              </details>
            )}
          </Card>
        </div>
      )}
    </Page>
  )
}

export default ProblemsView
