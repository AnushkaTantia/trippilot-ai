import { useState, type KeyboardEvent } from 'react'

import { niceTicks } from '../../lib/admin'
import type { Hour } from '../../types/admin'

const hourName = (startedAt: string) =>
  new Date(`${startedAt}Z`).toLocaleTimeString('en-IN', { hour: 'numeric', minute: '2-digit' })

const number = (value: number) => value.toLocaleString('en-IN')

const details = (hour: Hour) =>
  `${number(hour.errors)} failed, ${number(hour.slow)} slow, ${number(hour.refused)} refused`

/** One bar for every hour of the last day. The numbers are in the line above it, and in the table below it. */
function RequestChart({ hours }: { hours: Hour[] }) {
  const [chosen, setChosen] = useState(hours.length - 1)
  const ticks = niceTicks(Math.max(...hours.map(({ requests }) => requests)))
  const top = ticks[ticks.length - 1]
  const hour = hours[chosen]

  function move(event: KeyboardEvent) {
    const step = { ArrowRight: 1, ArrowLeft: -1 }[event.key]
    if (!step) return
    event.preventDefault()
    setChosen((old) => Math.min(hours.length - 1, Math.max(0, old + step)))
  }

  return (
    <div>
      <p aria-live="polite" className="min-h-14 text-slate-600">
        <strong className="text-xl text-slate-900">{number(hour.requests)}</strong> requests in the hour from{' '}
        {hourName(hour.startedAt)}
        <span className="block text-sm">{details(hour)}</span>
      </p>

      <div
        role="group"
        aria-label="Requests in each hour. Move with the arrow keys."
        tabIndex={0}
        onKeyDown={move}
        className="mt-4 flex gap-2 rounded"
      >
        <div aria-hidden className="relative h-44 w-[6ch] shrink-0 text-right text-xs text-slate-600">
          {ticks.map((tick) => (
            <span
              key={tick}
              className="absolute right-0 translate-y-1/2"
              style={{ bottom: `${(tick / top) * 100}%` }}
            >
              {number(tick)}
            </span>
          ))}
        </div>
        <div aria-hidden className="min-w-0 flex-1">
          <div className="relative h-44">
            {ticks.map((tick) => (
              <span
                key={tick}
                className="absolute inset-x-0 border-t border-slate-200"
                style={{ bottom: `${(tick / top) * 100}%` }}
              />
            ))}
            <div className="absolute inset-0 flex">
              {hours.map((one, index) => (
                <div
                  key={one.startedAt}
                  onPointerEnter={() => setChosen(index)}
                  onPointerDown={() => setChosen(index)}
                  className={`flex h-full flex-1 items-end justify-center px-px ${index === chosen ? 'bg-slate-100' : ''}`}
                >
                  <span
                    className={`w-full max-w-6 rounded-t ${index === chosen ? 'bg-brand-800' : 'bg-brand-500'}`}
                    style={{ height: one.requests === 0 ? 0 : `max(2px, ${(one.requests / top) * 100}%)` }}
                  />
                </div>
              ))}
            </div>
          </div>
          <div className="mt-2 flex text-xs text-slate-600">
            {hours
              .filter((_, index) => index % 6 === 0)
              .map((one) => (
                <span key={one.startedAt} className="w-1/4 truncate">
                  {hourName(one.startedAt)}
                </span>
              ))}
          </div>
        </div>
      </div>

      <details className="mt-4">
        <summary className="py-2 font-medium text-slate-800">Show the numbers as a table</summary>
        <div className="max-h-80 overflow-auto" tabIndex={0} role="region" aria-label="Requests as a table">
          <table className="w-full text-right text-sm tabular-nums">
            <thead className="text-slate-600">
              <tr className="border-b border-slate-200">
                {['From', 'Requests', 'Failed', 'Slow', 'Refused'].map((name) => (
                  <th key={name} scope="col" className="px-2 py-2 font-medium first:text-left">
                    {name}
                  </th>
                ))}
              </tr>
            </thead>
            <tbody>
              {[...hours].reverse().map((one) => (
                <tr key={one.startedAt} className="border-b border-slate-100">
                  <th scope="row" className="whitespace-nowrap px-2 py-1.5 text-left font-medium">
                    {hourName(one.startedAt)}
                  </th>
                  {[one.requests, one.errors, one.slow, one.refused].map((value, index) => (
                    <td key={index} className="px-2 py-1.5">
                      {number(value)}
                    </td>
                  ))}
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </details>
    </div>
  )
}

export default RequestChart
