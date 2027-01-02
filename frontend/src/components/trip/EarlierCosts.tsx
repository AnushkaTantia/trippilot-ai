import { UserPlus } from 'lucide-react'
import { useState } from 'react'

import { useAuth } from '../../context/AuthContext'
import { useAction } from '../../hooks/useAction'
import { money } from '../../lib/format'
import { shareEarlierCosts } from '../../services/tripDetailsService'
import type { Newcomer } from '../../types/trip-details'
import { primaryButton, Problem, secondaryButton, textButton } from '../ui/basics'

type Cost = Newcomer['costs'][number]

/** What the newcomer pays of it, once they share it */
const part = ({ amount, people, shared }: Cost) => amount / (shared ? people : people + 1)

interface EarlierCostsProps {
  tripId: number
  newcomer: Newcomer
  onSaved: () => void
}

/** Asks whether somebody who joined later shares what was paid before. Nothing changes without an answer. */
function EarlierCosts({ tripId, newcomer, onSaved }: EarlierCostsProps) {
  const { name, decided, costs } = newcomer
  const token = useAuth().token ?? ''
  const action = useAction()
  const [isOpen, setIsOpen] = useState(!decided)
  const [chosen, setChosen] = useState(() =>
    costs.filter((cost) => cost.shared || (!decided && cost.suggested)).map(({ id }) => id),
  )
  const total = costs.filter(({ id }) => chosen.includes(id)).reduce((sum, cost) => sum + part(cost), 0)

  function save(shared: number[]) {
    void action.run(async () => {
      await shareEarlierCosts(tripId, newcomer.userId, shared, token)
      setChosen(shared)
      setIsOpen(false)
      onSaved()
    })
  }

  if (!isOpen) {
    const count = costs.filter(({ shared }) => shared).length
    return (
      <div className="flex flex-wrap items-center justify-between gap-x-4 gap-y-1 rounded-2xl border border-slate-200 bg-white px-5 py-3">
        <p className="text-slate-700">
          {name} joined later and shares {count === 0 ? 'none' : `${count} of ${costs.length}`} of the earlier costs.
        </p>
        <button type="button" className={`${textButton} min-h-11`} onClick={() => setIsOpen(true)}>
          Change<span className="sr-only"> what {name} shares</span>
        </button>
      </div>
    )
  }

  return (
    <section className="rounded-2xl border border-accent-300 bg-accent-50 p-5 sm:p-6">
      <h2 className="flex items-start gap-3 text-xl font-semibold text-slate-900">
        <UserPlus aria-hidden className="mt-0.5 size-6 shrink-0 text-accent-700" />
        Share the earlier costs with {name} too?
      </h2>
      <p className="mt-2 text-slate-700">
        {name} joined after these were paid. Tick what {name} should share. Costs from now on are not changed by this.
      </p>
      <fieldset className="mt-4">
        <legend className="sr-only">Earlier costs</legend>
        <ul className="divide-y divide-accent-200 rounded-xl bg-white px-4">
          {costs.map((cost) => (
            <li key={cost.id}>
              <label className="flex min-h-14 cursor-pointer items-center gap-3 py-2">
                <input
                  type="checkbox"
                  className="size-5 shrink-0 accent-brand-700"
                  checked={chosen.includes(cost.id)}
                  onChange={(event) =>
                    setChosen((old) =>
                      event.target.checked ? [...old, cost.id] : old.filter((id) => id !== cost.id),
                    )
                  }
                />
                <span className="min-w-0 flex-1">
                  <span className="block font-medium text-slate-900">{cost.title}</span>
                  <span className="block text-sm text-slate-600">
                    {money(cost.amount)}, paid by {cost.paidByName}
                  </span>
                </span>
                <span className="text-right text-sm text-slate-700">{money(part(cost))} each</span>
              </label>
            </li>
          ))}
        </ul>
      </fieldset>
      <p aria-live="polite" className="mt-4 text-lg text-slate-900">
        {chosen.length === 0 ? (
          <>{name} pays nothing of these.</>
        ) : (
          <>
            {name} pays <strong>{money(total)}</strong> of these in all, and the others pay less.
          </>
        )}
      </p>
      <div className="mt-4 space-y-4">
        <Problem text={action.error} />
        <div className="flex flex-wrap gap-3">
          <button
            type="button"
            className={primaryButton}
            disabled={action.isBusy || (!decided && chosen.length === 0)}
            onClick={() => save(chosen)}
          >
            {decided ? 'Save' : 'Yes, share these'}
          </button>
          <button
            type="button"
            className={secondaryButton}
            disabled={action.isBusy}
            onClick={() => (decided ? setIsOpen(false) : save([]))}
          >
            {decided ? 'Go back' : 'No, share nothing'}
          </button>
        </div>
        {!decided && <p className="text-sm text-slate-600">You can change this later.</p>}
      </div>
    </section>
  )
}

export default EarlierCosts
