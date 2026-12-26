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
} from '../../services/tripDetailsService'
import { Card, Hint, inputClass, primaryButton, Problem } from '../ui/basics'

function ExpensesPanel({ tripId }: { tripId: number }) {
  const token = useAuth().token ?? ''
  const load = useCallback(async () => {
    const [costs, members] = await Promise.all([
      getExpenses(tripId, token),
      getMembers(tripId, token),
    ])
    return { costs, members }
  }, [tripId, token])
  const { data, error, reload } = useLoad(load)
  const action = useAction()
  const [title, setTitle] = useState('')
  const [amount, setAmount] = useState('')
  const [excluded, setExcluded] = useState<number[]>([])

  if (!data) return <Hint>{error ?? 'Loading costs...'}</Hint>

  const { costs, members } = data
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
      <Card title="Spent so far">
        <p className="text-3xl font-bold text-slate-900">{money(costs.total)}</p>
        {costs.budget != null && costs.budget > 0 && (
          <>
            <div className="mt-3 h-2 rounded-full bg-slate-100">
              <div
                className={`h-2 rounded-full ${costs.total > costs.budget ? 'bg-red-500' : 'bg-sky-500'}`}
                style={{
                  width: `${Math.min(100, (costs.total / costs.budget) * 100)}%`,
                }}
              />
            </div>
            <p className="mt-2 text-sm text-slate-500">
              of {money(costs.budget)} budget
            </p>
          </>
        )}
        {members.length > 1 && (
          <div className="mt-5 border-t border-slate-100 pt-4 text-sm">
            <h3 className="font-semibold text-slate-900">To settle up</h3>
            {costs.settlement.length === 0 && (
              <p className="mt-2 text-slate-500">Nobody owes anything.</p>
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
        <form onSubmit={submit} className="space-y-3">
          <input
            aria-label="What was it for?"
            className={inputClass}
            required
            maxLength={150}
            placeholder="Boat ride"
            value={title}
            onChange={(event) => setTitle(event.target.value)}
          />
          <input
            aria-label="Amount in rupees"
            type="number"
            className={inputClass}
            required
            min={0.01}
            step={0.01}
            placeholder="Amount in ₹"
            value={amount}
            onChange={(event) => setAmount(event.target.value)}
          />
          {members.length > 1 && (
            <fieldset className="text-sm text-slate-700">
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
          {costs.expenses.length === 0 && <Hint>No costs yet.</Hint>}
          <ul className="divide-y divide-slate-100">
            {costs.expenses.map((expense) => (
              <li key={expense.id} className="flex items-center gap-3 py-3 text-sm">
                <div className="min-w-0 flex-1">
                  <p className="font-medium text-slate-900">{expense.title}</p>
                  <p className="text-slate-500">Paid by {expense.paidByName}</p>
                </div>
                <span className="text-slate-900">{money(expense.amount)}</span>
                {!expense.fromBooking &&
                  (me?.role === 'OWNER' || me?.userId === expense.paidBy) && (
                    <button
                      type="button"
                      disabled={action.isBusy}
                      onClick={() => remove(expense.id)}
                      aria-label={`Delete ${expense.title}`}
                      className="font-medium text-red-600 hover:underline"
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
