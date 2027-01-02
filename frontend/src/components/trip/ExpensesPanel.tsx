import { useCallback, useState, type FormEvent } from 'react'

import { useAuth } from '../../context/AuthContext'
import { useAction } from '../../hooks/useAction'
import { useLoad } from '../../hooks/useLoad'
import { money } from '../../lib/format'
import {
  addExpense,
  deleteExpense,
  getExpenses,
  getMembers,
  getNewcomers,
} from '../../services/tripDetailsService'
import { Card, Hint, Loading, inputClass, labelClass, primaryButton, Problem } from '../ui/basics'
import EarlierCosts from './EarlierCosts'

function ExpensesPanel({ tripId }: { tripId: number }) {
  const token = useAuth().token ?? ''
  const load = useCallback(async () => {
    const [costs, members, newcomers] = await Promise.all([
      getExpenses(tripId, token),
      getMembers(tripId, token),
      getNewcomers(tripId, token),
    ])
    return { costs, members, newcomers }
  }, [tripId, token])
  const { data, error, reload } = useLoad(load)
  const action = useAction()
  const [title, setTitle] = useState('')
  const [amount, setAmount] = useState('')
  const [excluded, setExcluded] = useState<number[]>([])

  if (!data) return error ? <Problem text={error} onRetry={reload} /> : <Loading cards={2} />

  const { costs, members, newcomers } = data
  const me = members.find((member) => member.you)
  const sharedBy = members
    .map((member) => member.userId)
    .filter((id) => !excluded.includes(id))

  function submit(event: FormEvent) {
    event.preventDefault()
    void action.run(async () => {
      await addExpense(tripId, { title, amount: Number(amount), sharedBy }, token)
      setTitle('')
      setAmount('')
      reload()
    })
  }

  function remove(id: number) {
    void action.run(async () => {
      await deleteExpense(tripId, id, token)
      reload()
    })
  }

  return (
    <div className="grid items-start gap-5 lg:grid-cols-2">
      {newcomers.map((newcomer) => (
        <div key={newcomer.userId} className="lg:col-span-2">
          <EarlierCosts tripId={tripId} newcomer={newcomer} onSaved={reload} />
        </div>
      ))}

      <Card title="Spent so far">
        <p className="text-3xl font-bold text-slate-900">{money(costs.total)}</p>
        {costs.budget != null && costs.budget > 0 && (
          <>
            <div className="mt-3 h-2 rounded-full bg-slate-100">
              <div
                className={`h-2 rounded-full ${costs.total > costs.budget ? 'bg-red-500' : 'bg-brand-600'}`}
                style={{
                  width: `${Math.min(100, (costs.total / costs.budget) * 100)}%`,
                }}
              />
            </div>
            <p className="mt-2 text-sm text-slate-600">
              of {money(costs.budget)} budget
            </p>
          </>
        )}
        {members.length > 1 && (
          <div className="mt-5 border-t border-slate-100 pt-4">
            <h3 className="font-semibold text-slate-900">To settle up</h3>
            {costs.settlement.length === 0 && (
              <p className="mt-2 text-slate-600">Nobody owes anything.</p>
            )}
            <ul className="mt-2 space-y-1 text-slate-700">
              {costs.settlement.map((payment) => (
                <li key={`${payment.from}-${payment.to}`}>
                  {payment.from} pays {payment.to} {money(payment.amount)}
                </li>
              ))}
            </ul>
          </div>
        )}
      </Card>

      <Card title="Add a cost you paid">
        <form onSubmit={submit} className="space-y-4">
          <label className={labelClass}>
            What was it for?
            <input
              className={`${inputClass} mt-1.5`}
              required
              maxLength={150}
              placeholder="Boat ride"
              value={title}
              onChange={(event) => setTitle(event.target.value)}
            />
          </label>
          <label className={labelClass}>
            Amount in ₹
            <input
              type="number"
              inputMode="decimal"
              className={`${inputClass} mt-1.5`}
              required
              min={0.01}
              step={0.01}
              value={amount}
              onChange={(event) => setAmount(event.target.value)}
            />
          </label>
          {members.length > 1 && (
            <fieldset className="text-slate-700">
              <legend className="mb-1 font-medium">Shared by</legend>
              {members.map((member) => (
                <label key={member.userId} className="mr-4 inline-flex items-center gap-2">
                  <input
                    type="checkbox"
                    checked={!excluded.includes(member.userId)}
                    onChange={(event) =>
                      setExcluded((old) =>
                        event.target.checked
                          ? old.filter((id) => id !== member.userId)
                          : [...old, member.userId],
                      )
                    }
                  />
                  {member.name}
                </label>
              ))}
            </fieldset>
          )}
          <Problem text={action.error} />
          <button
            type="submit"
            className={primaryButton}
            disabled={action.isBusy || sharedBy.length === 0}
          >
            Add
          </button>
        </form>
      </Card>

      <div className="lg:col-span-2">
        <Card title="All costs">
          {costs.expenses.length === 0 && <Hint>No costs yet. Add what you pay, and see who owes whom.</Hint>}
          <ul className="divide-y divide-slate-100">
            {costs.expenses.map((expense) => (
              <li key={expense.id} className="flex items-center gap-3 py-3">
                <div className="min-w-0 flex-1">
                  <p className="font-medium text-slate-900">{expense.title}</p>
                  <p className="text-slate-600">Paid by {expense.paidByName}</p>
                </div>
                <span className="text-slate-900">{money(expense.amount)}</span>
                {!expense.fromBooking &&
                  (me?.role === 'OWNER' || me?.userId === expense.paidBy) && (
                    <button
                      type="button"
                      disabled={action.isBusy}
                      onClick={() => remove(expense.id)}
                      aria-label={`Delete ${expense.title}`}
                      className="rounded px-2 font-medium text-red-700 hover:underline"
                    >
                      Delete
                    </button>
                  )}
              </li>
            ))}
          </ul>
        </Card>
      </div>
    </div>
  )
}

export default ExpensesPanel
