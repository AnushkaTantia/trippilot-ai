import type { ReactNode } from 'react'

import { usually } from '../../lib/estimates'
import { money } from '../../lib/format'
import type { PriceRange } from '../../types/planning'

interface PriceCardProps {
  total: number
  /** Between which amounts it usually is */
  range?: PriceRange | null
  travelers: number
  budget?: number | null
  /** How much of the total is GST */
  taxes?: number | null
  /** What the money is for. Lines without a price are left out. */
  costs: [label: string, amount: number][]
  /** What to do next. Directly below the price, so that it is always on the screen. */
  action: ReactNode
  /** More about the price */
  children?: ReactNode
}

/** What the trip costs, and the next step. Stays in view beside the days. */
function PriceCard({ total, range, travelers, budget, taxes, costs, action, children }: PriceCardProps) {
  const left = budget == null ? null : budget - total
  return (
    <section aria-label="Price" className="rounded-2xl border border-slate-200 bg-white p-5">
      <p className="text-slate-600">Estimated cost</p>
      <p className="text-3xl font-bold tracking-tight text-slate-900">{money(total)}</p>
      {range && <p className="text-slate-600">{usually(range)}</p>}
      {travelers > 1 && (
        <p className="text-slate-600">{money(total / travelers)} for each person</p>
      )}
      {left != null && (
        <p className={`font-medium ${left < 0 ? 'text-red-700' : 'text-emerald-700'}`}>
          {left < 0 ? `${money(-left)} over your budget` : `${money(left)} under your budget`}
        </p>
      )}
      <div className="mt-4 grid gap-3">{action}</div>
      <dl className="mt-5 space-y-2">
        {costs
          .filter(([, amount]) => amount > 0)
          .map(([label, amount]) => (
            <div key={label} className="grid grid-cols-[1fr_auto] gap-x-3 gap-y-1">
              <dt className="text-slate-600">{label}</dt>
              <dd className="tabular-nums text-slate-900">{money(amount)}</dd>
              <div aria-hidden className="col-span-2 h-1 rounded-full bg-slate-100">
                <div
                  className="h-1 rounded-full bg-brand-600"
                  style={{ width: `${(amount / total) * 100}%` }}
                />
              </div>
            </div>
          ))}
      </dl>
      <details className="mt-5 border-t border-slate-100 pt-4 text-sm text-slate-700">
        <summary className="cursor-pointer text-base font-medium text-slate-800">
          {taxes ? `Taxes are included: about ${money(taxes)}` : 'Taxes are included'}
        </summary>
        <ul className="mt-3 list-disc space-y-1.5 pl-5">
          <li>
            <strong>5% GST:</strong> flights in economy, trains and buses with AC, cabs, restaurants, and hotel rooms up
            to ₹7,500 a night.
          </li>
          <li>
            <strong>18% GST:</strong> hotel rooms above ₹7,500 a night.
          </li>
          <li>
            <strong>No GST:</strong> trains and buses without AC, and entry to monuments.
          </li>
          <li>
            <strong>Not included:</strong> what a booking website takes for itself. IRCTC takes about ₹10 to ₹30 for a
            ticket, others often more. You see it on the last page before you pay.
          </li>
          <li>TripPilot takes nothing.</li>
        </ul>
      </details>
      {children}
    </section>
  )
}

export default PriceCard
